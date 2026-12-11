package com.barnabas.aimodeling.feature.changelog;

import com.barnabas.aimodeling.model.changelog.ChangeTurnStatus;
import com.barnabas.aimodeling.model.changelog.journal.ChangeRow;
import com.barnabas.aimodeling.model.changelog.journal.FileSnapshot;
import com.barnabas.aimodeling.model.changelog.journal.SnapshotRow;
import com.barnabas.aimodeling.model.changelog.journal.ToolClassification;
import com.barnabas.aimodeling.model.changelog.journal.ToolClassification.ChangeKind;
import com.barnabas.aimodeling.model.changelog.journal.ToolClassification.StructureOpDetail;
import com.barnabas.aimodeling.model.changelog.journal.TurnFileDiff;
import com.barnabas.aimodeling.model.changelog.journal.TurnRow;
import com.barnabas.aimodeling.platform.merlin.context.MerlinContext;
import com.barnabas.aimodeling.platform.merlin.context.MerlinContextHolder;
import com.barnabas.aimodeling.platform.sse.ProgressEvent;
import com.barnabas.aimodeling.platform.sse.ProgressPublisher;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import dev.langchain4j.agent.tool.ToolExecutionRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Component
public class ChangeJournalService {

    private static final Logger log = LoggerFactory.getLogger(ChangeJournalService.class);
    private static final int SNIPPET_MAX_LENGTH = 120;
    private static final int SNAPSHOT_KEEP_TURNS = 50;

    public static final String BARRIER_SNAPSHOT_FAILED = "snapshot_failed";
    public static final String BARRIER_DELETED_PROJECT = "deleted_project";

    private final ChangeLogDao dao;
    private final SnapshotService snapshotService;
    private final ProgressPublisher progressPublisher;
    private final ObjectMapper mapper = new ObjectMapper();
    private final ConcurrentMap<String, TurnCapture> activeTurns = new ConcurrentHashMap<>();

    public ChangeJournalService(ChangeLogDao dao, SnapshotService snapshotService,
                                ProgressPublisher progressPublisher) {
        this.dao = dao;
        this.snapshotService = snapshotService;
        this.progressPublisher = progressPublisher;
    }

    public void beginTurn(String workspaceId, String prompt) {
        try {
            activeTurns.put(workspaceId,
                    new TurnCapture(
                            UUID.randomUUID().toString(),
                            workspaceId,
                            snippet(prompt),
                            System.currentTimeMillis()));
        } catch (RuntimeException e) {
            log.warn("Change capture beginTurn failed for workspace {}: {}", workspaceId, e.toString());
        }
    }

    public void beforeMutatingTool(MerlinContext ctx, ToolExecutionRequest request) {
        try {
            TurnCapture turn = activeTurns.get(ctx.getWorkspaceId());
            if (turn == null) {
                return;
            }
            ToolClassification classification = ToolChangeClassifier.classify(request.name(), request.arguments());
            switch (classification.kind()) {
                case CONTENT -> beforeContent(turn, classification);
                case FILE_OP -> beforeFileOp(turn, classification);
                case INFO, IGNORED -> {
                }
            }
        } catch (RuntimeException e) {
            log.warn("Change capture before tool {} failed: {}", request.name(), e.toString());
        }
    }

    public void afterMutatingTool(MerlinContext ctx, ToolExecutionRequest request, boolean ok) {
        try {
            TurnCapture turn = activeTurns.get(ctx.getWorkspaceId());
            if (turn == null) {
                return;
            }
            ToolClassification classification = ToolChangeClassifier.classify(request.name(), request.arguments());
            if (classification.kind() == ChangeKind.IGNORED) {
                return;
            }
            ensureTurnRow(turn);
            dao.insertChange(new ChangeRow(turn.turnId, turn.seq++, request.name(),
                    classification.path(), summaryJson(classification, turn), ok ? "ok" : "failed"));
            if (ok && classification.kind() == ChangeKind.FILE_OP) {
                applyFileOpState(turn, classification);
            }
            if (classification.kind() == ChangeKind.CONTENT && classification.path() != null) {
                turn.touchedFiles.add(classification.path());
            }
        } catch (RuntimeException e) {
            log.warn("Change capture after tool {} failed: {}", request.name(), e.toString());
        }
    }

    public void abortTurn(String workspaceId) {
        try {
            activeTurns.remove(workspaceId);
        } catch (RuntimeException e) {
            log.warn("Change capture abortTurn failed for workspace {}: {}", workspaceId, e.toString());
        }
    }

    public void clearWorkspace(String workspaceId) {
        try {
            activeTurns.remove(workspaceId);
            dao.deleteWorkspace(workspaceId);
        } catch (RuntimeException e) {
            log.warn("Change capture clearWorkspace failed for workspace {}: {}", workspaceId, e.toString());
        }
    }

    public void completeTurn(String workspaceId, MerlinContext ctx) {
        try {
            TurnCapture turn = activeTurns.remove(workspaceId);
            if (turn == null || !turn.rowInserted) {
                return;
            }
            MerlinContextHolder.set(ctx);
            try {
                finalizeTurn(turn);
            } finally {
                MerlinContextHolder.clear();
            }
            dao.pruneSnapshots(workspaceId, SNAPSHOT_KEEP_TURNS);
            progressPublisher.publish(workspaceId, ProgressEvent.of("changes.updated", null));
        } catch (RuntimeException e) {
            log.warn("Change capture completeTurn failed for workspace {}: {}", workspaceId, e.toString());
        }
    }

    private void finalizeTurn(TurnCapture turn) {
        Set<String> currentRuletrees = new HashSet<>(snapshotService.listRuletreePaths());
        Set<String> afterFiles = new LinkedHashSet<>(turn.touchedFiles);
        if (turn.deletionSnapshotDone) {
            afterFiles.addAll(turn.snapshottedFiles);
        }
        boolean anyRemovedElements = false;
        for (String path : afterFiles) {
            if (!currentRuletrees.contains(path)) {
                continue;
            }
            try {
                FileSnapshot after = snapshotService.captureFile(path);
                insertSnapshots(turn.turnId, path, ChangeLogDao.KIND_AFTER, after);
                FileSnapshot before = loadBeforeSnapshot(turn.turnId, path);
                if (before == null && !turn.createdFiles.contains(path)) {
                    continue;
                }
                TurnFileDiff diff = TurnDiffCalculator.diff(before, after);
                if (diff.hasRemovals()) {
                    anyRemovedElements = true;
                }
                if (!diff.isEmpty() || diff.createdInTurn()) {
                    insertDiffRows(turn.turnId, path, diff);
                }
            } catch (Exception e) {
                log.warn("After-snapshot of {} failed for turn {}: {}", path, turn.turnId, e.toString());
                turn.snapshotFailed = true;
            }
        }
        finalizeStatus(turn, currentRuletrees, anyRemovedElements);
    }

    private void finalizeStatus(TurnCapture turn, Set<String> currentRuletrees, boolean anyRemovedElements) {
        List<String> reasons = new ArrayList<>();
        if (turn.snapshotFailed) {
            reasons.add(BARRIER_SNAPSHOT_FAILED);
        }
        if (turn.preexistingProjectDeleteTargets.stream()
                .anyMatch(project -> currentRuletrees.stream().noneMatch(path -> isUnder(path, project)))) {
            reasons.add(BARRIER_DELETED_PROJECT);
        }
        if (reasons.isEmpty()) {
            dao.updateTurnStatus(turn.turnId, ChangeTurnStatus.TRACKED, null);
        } else {
            dao.updateTurnStatus(turn.turnId, ChangeTurnStatus.BARRIER, reasons.get(0));
        }
    }

    private void insertSnapshots(String turnId, String path, String kind, FileSnapshot snapshot) throws Exception {
        dao.insertSnapshot(new SnapshotRow(turnId, path, kind,
                ChangeLogDao.DOMAIN_STRUCTURE, SnapshotCodec.structurePayload(snapshot)));
        dao.insertSnapshot(new SnapshotRow(turnId, path, kind,
                ChangeLogDao.DOMAIN_RULES, SnapshotCodec.rulesPayload(snapshot)));
        dao.insertSnapshot(new SnapshotRow(turnId, path, kind,
                ChangeLogDao.DOMAIN_STRUCTURAL_RULES, SnapshotCodec.definitionPayload(snapshot)));
    }

    private void insertDiffRows(String turnId, String path, TurnFileDiff diff) throws Exception {
        Map<String, Object> structure = new LinkedHashMap<>();
        structure.put("createdInTurn", diff.createdInTurn());
        structure.put("addedElementIds", diff.addedElementIds());
        structure.put("changedElementIds", diff.changedElementIds());
        structure.put("removedElementIds", diff.removedElementIds());
        structure.put("changedProps", diff.changedProps());
        dao.insertSnapshot(new SnapshotRow(turnId, path, ChangeLogDao.KIND_DIFF,
                ChangeLogDao.DOMAIN_STRUCTURE, mapper.writeValueAsString(structure)));

        Map<String, Object> rules = new LinkedHashMap<>();
        rules.put("createdInTurn", diff.createdInTurn());
        rules.put("addedRuleIds", diff.addedRuleIds());
        rules.put("changedRuleIds", diff.changedRuleIds());
        rules.put("removedRuleIds", diff.removedRuleIds());
        rules.put("addedGroupIds", diff.addedGroupIds());
        rules.put("changedGroupIds", diff.changedGroupIds());
        rules.put("removedGroupIds", diff.removedGroupIds());
        dao.insertSnapshot(new SnapshotRow(turnId, path, ChangeLogDao.KIND_DIFF,
                ChangeLogDao.DOMAIN_RULES, mapper.writeValueAsString(rules)));
    }

    private FileSnapshot loadBeforeSnapshot(String turnId, String path) throws Exception {
        Optional<String> structureJson = dao.loadSnapshotJson(turnId, path,
                ChangeLogDao.KIND_BEFORE, ChangeLogDao.DOMAIN_STRUCTURE);
        Optional<String> rulesJson = dao.loadSnapshotJson(turnId, path,
                ChangeLogDao.KIND_BEFORE, ChangeLogDao.DOMAIN_RULES);
        Optional<String> definitionJson = dao.loadSnapshotJson(turnId, path,
                ChangeLogDao.KIND_BEFORE, ChangeLogDao.DOMAIN_STRUCTURAL_RULES);
        if (structureJson.isEmpty() && rulesJson.isEmpty()) {
            return null;
        }
        return SnapshotCodec.parse(path, structureJson.orElse(null), rulesJson.orElse(null),
                definitionJson.orElse(null));
    }

    private void beforeContent(TurnCapture turn, ToolClassification classification) {
        if (classification.path() == null) {
            return;
        }
        ensureTurnRow(turn);
        ensureBeforeSnapshot(turn, classification.path());
        Set<String> createdNames = turn.createdElementNames.computeIfAbsent(
                classification.path(),
                k -> new HashSet<>());
        for (StructureOpDetail op : classification.structureOps()) {
            switch (op.effect()) {
                case ADDS -> {
                    if (op.name() != null) {
                        createdNames.add(op.name());
                    }
                }
                case DELETES -> snapshotAllRuletrees(turn);
                case NONE -> {
                }
            }
        }
    }

    private void beforeFileOp(TurnCapture turn, ToolClassification classification) {
        if (classification.path() == null) {
            return;
        }
        ensureTurnRow(turn);
        switch (classification.fileOp()) {
            case DELETE_FILE -> {
                if (ToolChangeClassifier.isRuletree(classification.path())) {
                    String fileType = null;
                    try {
                        fileType = snapshotService.fileType(classification.path());
                    } catch (RuntimeException e) {
                        log.warn("Could not resolve file type of {}: {}", classification.path(), e.toString());
                    }
                    if (fileType != null) {
                        turn.deletedFileTypes.put(classification.path(), fileType);
                    }
                    snapshotAllRuletrees(turn);
                }
            }
            case DELETE_FOLDER -> {
                if (hasRuletreesUnder(classification.path())) {
                    snapshotAllRuletrees(turn);
                }
            }
            case DELETE_PROJECT -> {
                if (hasRuletreesUnder(classification.path())) {
                    snapshotAllRuletrees(turn);
                    boolean createdClean = turn.createdProjects.contains(classification.path())
                            && turn.movedInDestinations.stream().noneMatch(p -> isUnder(p, classification.path()));
                    if (!createdClean) {
                        turn.preexistingProjectDeleteTargets.add(classification.path());
                        barrier(turn, BARRIER_DELETED_PROJECT);
                    }
                }
            }
            default -> {
            }
        }
    }

    private void ensureBeforeSnapshot(TurnCapture turn, String path) {
        if (!ToolChangeClassifier.isRuletree(path)) {
            return;
        }
        if (turn.snapshottedFiles.contains(path) || turn.createdFiles.contains(path)) {
            return;
        }
        try {
            if (!snapshotService.fileExists(path)) {
                return;
            }
            FileSnapshot snapshot = snapshotService.captureFile(path);
            insertSnapshots(turn.turnId, path, ChangeLogDao.KIND_BEFORE, snapshot);
            turn.snapshottedFiles.add(path);
        } catch (Exception e) {
            log.warn("Before-snapshot of {} failed for turn {}: {}", path, turn.turnId, e.toString());
            turn.snapshotFailed = true;
            barrier(turn, BARRIER_SNAPSHOT_FAILED);
        }
    }

    private void snapshotAllRuletrees(TurnCapture turn) {
        if (turn.deletionSnapshotDone) {
            return;
        }
        turn.deletionSnapshotDone = true;
        try {
            dao.insertSnapshot(new SnapshotRow(turn.turnId, ChangeLogDao.WORKSPACE_PATH,
                    ChangeLogDao.KIND_BEFORE, ChangeLogDao.DOMAIN_PRODUCTS,
                    mapper.writeValueAsString(snapshotService.listProducts())));
            for (String path : snapshotService.listRuletreePaths()) {
                ensureBeforeSnapshot(turn, path);
            }
        } catch (Exception e) {
            log.warn("Snapshot-all for turn {} failed: {}", turn.turnId, e.toString());
            turn.snapshotFailed = true;
            barrier(turn, BARRIER_SNAPSHOT_FAILED);
        }
    }

    private void applyFileOpState(TurnCapture turn, ToolClassification classification) {
        switch (classification.fileOp()) {
            case CREATE_FILE -> {
                turn.createdFiles.add(classification.path());
                if (ToolChangeClassifier.isRuletree(classification.path())) {
                    turn.touchedFiles.add(classification.path());
                }
            }
            case CREATE_FOLDER -> turn.createdFolders.add(classification.path());
            case CREATE_PROJECT -> turn.createdProjects.add(classification.path());
            case DELETE_FILE -> {
                if (ToolChangeClassifier.isRuletree(classification.path())) {
                    turn.touchedFiles.add(classification.path());
                }
            }
            case MOVE_FILE -> applyMoveFile(turn, classification.path(), classification.destinationPath());
            case MOVE_FOLDER -> applyMoveFolder(turn, classification.path(), classification.destinationPath());
            case DELETE_FOLDER, DELETE_PROJECT -> {
            }
        }
    }

    private void applyMoveFile(TurnCapture turn, String source, String destination) {
        if (destination == null) {
            return;
        }
        if (turn.createdFiles.remove(source)) {
            turn.createdFiles.add(destination);
        } else if (ToolChangeClassifier.isRuletree(destination)) {
            turn.movedInDestinations.add(destination);
        }
        if (turn.snapshottedFiles.remove(source)) {
            turn.snapshottedFiles.add(destination);
        }
        if (turn.touchedFiles.remove(source)) {
            turn.touchedFiles.add(destination);
        }
        Set<String> names = turn.createdElementNames.remove(source);
        if (names != null) {
            turn.createdElementNames.put(destination, names);
        }
    }

    private void applyMoveFolder(TurnCapture turn, String source, String destination) {
        if (destination == null) {
            return;
        }
        boolean created = turn.createdFolders.remove(source);
        rewritePrefix(turn.createdFiles, source, destination);
        rewritePrefix(turn.createdFolders, source, destination);
        rewritePrefix(turn.snapshottedFiles, source, destination);
        rewritePrefix(turn.touchedFiles, source, destination);
        rewritePrefix(turn.movedInDestinations, source, destination);
        rewriteMapKeys(turn.createdElementNames, source, destination);
        if (created) {
            turn.createdFolders.add(destination);
        } else {
            turn.movedInDestinations.add(destination);
        }
    }

    private static void rewritePrefix(Set<String> paths, String source, String destination) {
        List<String> hits = new ArrayList<>();
        for (String path : paths) {
            if (path.equals(source) || isUnder(path, source)) {
                hits.add(path);
            }
        }
        for (String hit : hits) {
            paths.remove(hit);
            paths.add(destination + hit.substring(source.length()));
        }
    }

    private static void rewriteMapKeys(Map<String, Set<String>> byPath, String source, String destination) {
        List<String> hits = new ArrayList<>();
        for (String path : byPath.keySet()) {
            if (path.equals(source) || isUnder(path, source)) {
                hits.add(path);
            }
        }
        for (String hit : hits) {
            byPath.put(destination + hit.substring(source.length()), byPath.remove(hit));
        }
    }

    private boolean hasRuletreesUnder(String containerPath) {
        for (String path : snapshotService.listRuletreePaths()) {
            if (isUnder(path, containerPath)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isUnder(String path, String containerPath) {
        return path.startsWith(containerPath + "/");
    }

    private void ensureTurnRow(TurnCapture turn) {
        if (turn.rowInserted) {
            return;
        }
        dao.insertTurn(new TurnRow(turn.turnId, turn.workspaceId, turn.snippet, turn.startedAt,
                ChangeTurnStatus.TRACKED, false, null));
        turn.rowInserted = true;
        if (turn.barrier) {
            dao.updateTurnStatus(turn.turnId, ChangeTurnStatus.BARRIER, turn.barrierReason);
        }
    }

    private void barrier(TurnCapture turn, String reason) {
        if (turn.barrier) {
            return;
        }
        turn.barrier = true;
        turn.barrierReason = reason;
        if (turn.rowInserted) {
            dao.updateTurnStatus(turn.turnId, ChangeTurnStatus.BARRIER, reason);
        }
    }

    private String summaryJson(ToolClassification classification, TurnCapture turn) {
        try {
            ObjectNode summary = mapper.createObjectNode();
            switch (classification.kind()) {
                case CONTENT -> {
                    if (!classification.structureOps().isEmpty()) {
                        ArrayNode ops = summary.putArray("ops");
                        for (StructureOpDetail op : classification.structureOps()) {
                            ObjectNode entry = ops.addObject();
                            entry.put("op", op.op());
                            if (op.name() != null) {
                                entry.put("name", op.name());
                            }
                        }
                    }
                }
                case FILE_OP -> {
                    summary.put("fileOp", classification.fileOp().name());
                    if (classification.destinationPath() != null) {
                        summary.put("source", classification.path());
                        summary.put("destination", classification.destinationPath());
                    }
                    if (classification.fileOp() == ToolClassification.FileOpType.DELETE_FILE
                            && turn.deletedFileTypes.containsKey(classification.path())) {
                        summary.put("fileType", turn.deletedFileTypes.get(classification.path()));
                    }
                    boolean fileTarget = classification.fileOp() == ToolClassification.FileOpType.CREATE_FILE
                            || classification.fileOp() == ToolClassification.FileOpType.DELETE_FILE
                            || classification.fileOp() == ToolClassification.FileOpType.MOVE_FILE;
                    if (fileTarget && !ToolChangeClassifier.isRuletree(classification.path())) {
                        summary.put("infoOnly", true);
                    }
                }
                case INFO -> summary.put("infoOnly", true);
                case IGNORED -> {
                }
            }
            return mapper.writeValueAsString(summary);
        } catch (Exception e) {
            return "{}";
        }
    }

    private static String snippet(String prompt) {
        if (prompt == null) {
            return "";
        }
        String stripped = prompt.strip();
        return stripped.length() <= SNIPPET_MAX_LENGTH ? stripped : stripped.substring(0, SNIPPET_MAX_LENGTH);
    }

    private static final class TurnCapture {
        final String turnId;
        final String workspaceId;
        final String snippet;
        final long startedAt;
        final Set<String> snapshottedFiles = new HashSet<>();
        final Set<String> createdFiles = new HashSet<>();
        final Set<String> createdFolders = new HashSet<>();
        final Set<String> createdProjects = new HashSet<>();
        final Set<String> movedInDestinations = new HashSet<>();
        final Set<String> touchedFiles = new LinkedHashSet<>();
        final Map<String, Set<String>> createdElementNames = new HashMap<>();
        final Map<String, String> deletedFileTypes = new HashMap<>();
        final Set<String> preexistingProjectDeleteTargets = new HashSet<>();
        int seq;
        boolean rowInserted;
        boolean barrier;
        String barrierReason;
        boolean deletionSnapshotDone;
        boolean snapshotFailed;

        TurnCapture(String turnId, String workspaceId, String snippet, long startedAt) {
            this.turnId = turnId;
            this.workspaceId = workspaceId;
            this.snippet = snippet;
            this.startedAt = startedAt;
        }
    }
}
