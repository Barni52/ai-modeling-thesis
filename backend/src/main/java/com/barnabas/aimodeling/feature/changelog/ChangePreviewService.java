package com.barnabas.aimodeling.feature.changelog;

import com.barnabas.aimodeling.chat.cancel.TurnRegistry;
import com.barnabas.aimodeling.feature.changelog.SnapshotService.FileCapture;
import com.barnabas.aimodeling.feature.product.InScopeElements;
import com.barnabas.aimodeling.feature.rule.serializer.RuleGlossRenderer;
import com.barnabas.aimodeling.feature.rule.serializer.RuleSerializationService;
import com.barnabas.aimodeling.model.changelog.ChangeTurnStatus;
import com.barnabas.aimodeling.model.changelog.PropChange;
import com.barnabas.aimodeling.model.changelog.api.ChangeRowStatus;
import com.barnabas.aimodeling.model.changelog.api.ChangesPreview;
import com.barnabas.aimodeling.model.changelog.api.FileChangePreview;
import com.barnabas.aimodeling.model.changelog.api.FileChangeStatus;
import com.barnabas.aimodeling.model.changelog.api.RulePreview;
import com.barnabas.aimodeling.model.changelog.api.StructuralRulePreview;
import com.barnabas.aimodeling.model.changelog.api.StructureRow;
import com.barnabas.aimodeling.model.changelog.api.StructureRowKind;
import com.barnabas.aimodeling.model.changelog.api.TurnSideEffect;
import com.barnabas.aimodeling.model.changelog.journal.ChangeRow;
import com.barnabas.aimodeling.model.changelog.journal.FileSnapshot;
import com.barnabas.aimodeling.model.changelog.journal.SnapshotRow;
import com.barnabas.aimodeling.model.changelog.journal.TurnFileDiff;
import com.barnabas.aimodeling.model.changelog.journal.TurnRow;
import com.barnabas.aimodeling.model.product.Element;
import com.barnabas.aimodeling.model.product.ProductEntry;
import com.barnabas.aimodeling.model.rule.ElementMeta;
import com.barnabas.aimodeling.model.rule.NodeDetail;
import com.barnabas.aimodeling.model.rule.RenderedRule;
import com.barnabas.aimodeling.model.rule.Rule;
import com.barnabas.aimodeling.model.structuralrule.ConsistsOfEntry;
import com.barnabas.aimodeling.model.structuralrule.DefinitionInfo;
import com.barnabas.aimodeling.model.structuralrule.StructuralRuleType;
import com.barnabas.aimodeling.platform.merlin.context.MerlinContext;
import com.barnabas.aimodeling.platform.merlin.context.MerlinContextFactory;
import com.barnabas.aimodeling.platform.merlin.context.MerlinContextHolder;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

@Component
public class ChangePreviewService {

    private static final Logger log = LoggerFactory.getLogger(ChangePreviewService.class);

    private final ChangeLogDao dao;
    private final SnapshotService snapshotService;
    private final TurnRegistry turnRegistry;
    private final MerlinContextFactory merlinContextFactory;
    private final RuleSerializationService ruleSerializationService;
    private final RuleGlossRenderer ruleGlossRenderer;
    private final ChangeQueryService changeQueryService;
    private final ObjectMapper mapper = new ObjectMapper();

    public ChangePreviewService(ChangeLogDao dao,
                                SnapshotService snapshotService,
                                TurnRegistry turnRegistry,
                                MerlinContextFactory merlinContextFactory,
                                RuleSerializationService ruleSerializationService,
                                RuleGlossRenderer ruleGlossRenderer,
                                ChangeQueryService changeQueryService) {
        this.dao = dao;
        this.snapshotService = snapshotService;
        this.turnRegistry = turnRegistry;
        this.merlinContextFactory = merlinContextFactory;
        this.ruleSerializationService = ruleSerializationService;
        this.ruleGlossRenderer = ruleGlossRenderer;
        this.changeQueryService = changeQueryService;
    }

    public ChangesPreview preview(String workspaceId, String anchorTurnId) {
        if (turnRegistry.isActive(workspaceId)) {
            throw new PreviewConflictException("turn_active", null);
        }
        TurnRow anchor = dao.findTurn(anchorTurnId).orElse(null);
        if (anchor == null || !workspaceId.equals(anchor.workspaceId())) {
            throw new PreviewConflictException("unknown_anchor", anchorTurnId);
        }
        List<TurnRow> covered = dao.listTurnsFrom(workspaceId, anchorTurnId).stream()
                .filter(turn -> turn.status() != ChangeTurnStatus.REVERTED)
                .toList();

        String blockedReason = null;
        for (int i = covered.size() - 1; i >= 0; i--) {
            TurnRow turn = covered.get(i);
            if (turn.status() == ChangeTurnStatus.BARRIER) {
                blockedReason = turn.barrierReason() != null ? turn.barrierReason() : "barrier";
                break;
            }
            if (changeQueryService.needsBeforeSnapshots(turn.id()) && !dao.hasBeforeSnapshots(turn.id())) {
                blockedReason = "snapshots_expired";
                break;
            }
        }

        List<Move> moves = collectMoves(covered);
        Map<String, LogicalFile> files = new LinkedHashMap<>();
        Set<TurnSideEffect> notCovered = new LinkedHashSet<>();
        registerFiles(covered, moves, files, notCovered);
        attachSnapshotRefs(covered, moves, files);

        List<FileChangePreview> previewFiles = new ArrayList<>();
        MerlinContext ctx = merlinContextFactory.create(workspaceId);
        MerlinContextHolder.set(ctx);
        try {
            Set<String> existing = new HashSet<>(snapshotService.listRuletreePaths());
            for (LogicalFile file : files.values()) {
                try {
                    if (existing.contains(file.currentPath)) {
                        previewFiles.add(buildFile(file));
                    } else if (file.earliestBeforeTurn != null && !file.createdInRange) {
                        previewFiles.add(buildDeletedFile(file));
                        notCovered.add(new TurnSideEffect("re-linking", file.currentPath));
                    }
                } catch (Exception e) {
                    log.warn("Preview of {} failed: {}", file.currentPath, e.toString());
                }
            }
        } finally {
            MerlinContextHolder.clear();
        }

        return new ChangesPreview(anchorTurnId,
                covered.stream().map(TurnRow::id).toList(),
                blockedReason == null && !covered.isEmpty(),
                blockedReason,
                previewFiles,
                new ArrayList<>(notCovered));
    }

    private record Move(long startedAt, int seq, String source, String destination, boolean folder) {
    }

    private static final class LogicalFile {
        String currentPath;
        String originalPath;
        boolean createdInRange;
        final Attribution attribution = new Attribution();
        TurnRow earliestBeforeTurn;
        String earliestBeforePath;
        TurnRow newestAfterTurn;
        String newestAfterPath;
    }

    private static final class Attribution {
        final Set<String> addedElements = new HashSet<>();
        final Set<String> changedElements = new HashSet<>();
        final Set<String> removedElements = new HashSet<>();
        final Set<String> addedRules = new HashSet<>();
        final Set<String> changedRules = new HashSet<>();
        final Set<String> removedRules = new HashSet<>();
    }

    private List<Move> collectMoves(List<TurnRow> covered) {
        List<Move> moves = new ArrayList<>();
        for (TurnRow turn : covered) {
            for (ChangeRow change : dao.listChanges(turn.id())) {
                if (!"ok".equals(change.status())) {
                    continue;
                }
                JsonNode summary = parse(change.summaryJson());
                String fileOp = summary.path("fileOp").asText(null);
                String source = summary.path("source").asText(null);
                String destination = summary.path("destination").asText(null);
                if (source == null || destination == null) {
                    continue;
                }
                if ("MOVE_FILE".equals(fileOp)) {
                    moves.add(new Move(turn.startedAt(), change.seq(), source, destination, false));
                } else if ("MOVE_FOLDER".equals(fileOp)) {
                    moves.add(new Move(turn.startedAt(), change.seq(), source, destination, true));
                }
            }
        }
        return moves;
    }

    private static String bridge(List<Move> moves, String path, long fromStartedAt, int fromSeq) {
        for (Move move : moves) {
            boolean later = move.startedAt() > fromStartedAt
                    || (move.startedAt() == fromStartedAt && move.seq() > fromSeq);
            if (!later) {
                continue;
            }
            if (move.folder()) {
                if (path.equals(move.source()) || path.startsWith(move.source() + "/")) {
                    path = move.destination() + path.substring(move.source().length());
                }
            } else if (path.equals(move.source())) {
                path = move.destination();
            }
        }
        return path;
    }

    private void registerFiles(List<TurnRow> covered, List<Move> moves,
                               Map<String, LogicalFile> files, Set<TurnSideEffect> notCovered) {
        for (TurnRow turn : covered) {
            for (ChangeRow change : dao.listChanges(turn.id())) {
                JsonNode summary = parse(change.summaryJson());
                if (summary.path("infoOnly").asBoolean(false)) {
                    notCovered.add(new TurnSideEffect(change.tool(), change.filePath()));
                    continue;
                }
                String fileOp = summary.path("fileOp").asText(null);
                String path = change.filePath();
                if (path == null) {
                    continue;
                }
                if (fileOp == null) {
                    register(files, moves, path, turn, change.seq(), false);
                } else if ("CREATE_FILE".equals(fileOp) && "ok".equals(change.status())) {
                    LogicalFile file = register(files, moves, path, turn, change.seq(), false);
                    file.createdInRange = true;
                } else if (("DELETE_FILE".equals(fileOp) || "MOVE_FILE".equals(fileOp))
                        && ToolChangeClassifier.isRuletree(path)) {
                    register(files, moves, path, turn, change.seq(), "MOVE_FILE".equals(fileOp));
                }
            }
            for (SnapshotRow diff : dao.listSnapshots(turn.id(), ChangeLogDao.KIND_DIFF)) {
                LogicalFile file = register(files, moves, diff.filePath(), turn, Integer.MAX_VALUE, false);
                mergeAttribution(file.attribution, parse(diff.payloadJson()));
            }
        }
    }

    private LogicalFile register(Map<String, LogicalFile> files, List<Move> moves,
                                 String pathAtTurn, TurnRow turn, int seq, boolean isMoveSource) {
        String currentPath = bridge(moves, pathAtTurn, turn.startedAt(), isMoveSource ? seq - 1 : seq);
        LogicalFile file = files.computeIfAbsent(currentPath, key -> {
            LogicalFile created = new LogicalFile();
            created.currentPath = key;
            created.originalPath = pathAtTurn;
            return created;
        });
        return file;
    }

    private void attachSnapshotRefs(List<TurnRow> covered, List<Move> moves, Map<String, LogicalFile> files) {
        for (TurnRow turn : covered) {
            for (SnapshotRow row : dao.listSnapshots(turn.id(), ChangeLogDao.KIND_BEFORE)) {
                if (!ChangeLogDao.DOMAIN_STRUCTURE.equals(row.domain())) {
                    continue;
                }
                String currentPath = bridge(moves, row.filePath(), turn.startedAt(), Integer.MAX_VALUE);
                LogicalFile file = files.get(currentPath);
                if (file != null && file.earliestBeforeTurn == null) {
                    file.earliestBeforeTurn = turn;
                    file.earliestBeforePath = row.filePath();
                }
            }
            for (SnapshotRow row : dao.listSnapshots(turn.id(), ChangeLogDao.KIND_AFTER)) {
                if (!ChangeLogDao.DOMAIN_STRUCTURE.equals(row.domain())) {
                    continue;
                }
                String currentPath = bridge(moves, row.filePath(), turn.startedAt(), Integer.MAX_VALUE);
                LogicalFile file = files.get(currentPath);
                if (file != null) {
                    file.newestAfterTurn = turn;
                    file.newestAfterPath = row.filePath();
                }
            }
        }
    }

    private void mergeAttribution(Attribution attribution, JsonNode diff) {
        addAll(attribution.addedElements, diff.path("addedElementIds"));
        addAll(attribution.changedElements, diff.path("changedElementIds"));
        addAll(attribution.removedElements, diff.path("removedElementIds"));
        addAll(attribution.addedRules, diff.path("addedRuleIds"));
        addAll(attribution.changedRules, diff.path("changedRuleIds"));
        addAll(attribution.removedRules, diff.path("removedRuleIds"));
    }

    private FileChangePreview buildFile(LogicalFile file) throws Exception {
        FileCapture capture = snapshotService.captureFileWithScope(file.currentPath);
        FileSnapshot current = capture.snapshot();
        InScopeElements scope = capture.scope();

        FileSnapshot baseline = file.createdInRange || file.earliestBeforeTurn == null ? null
                : loadSnapshot(file.earliestBeforeTurn.id(), file.earliestBeforePath, ChangeLogDao.KIND_BEFORE);
        boolean created = file.createdInRange;
        FileSnapshot rowBaseline = created
                ? new FileSnapshot(file.currentPath, List.of(), List.of(), List.of(), null)
                : baseline != null ? baseline : current;
        TurnFileDiff realDiff = TurnDiffCalculator.diff(created ? null : rowBaseline, current);

        boolean manualDrift = false;
        if (file.newestAfterTurn != null) {
            FileSnapshot after = loadSnapshot(file.newestAfterTurn.id(), file.newestAfterPath, ChangeLogDao.KIND_AFTER);
            if (after != null) {
                manualDrift = !TurnDiffCalculator.diff(after, current).isEmpty();
            }
        }

        InScopeElements beforeScope = new InScopeElements(
                typedElements(rowBaseline.elements()), scope.relatedElements(), scope.products());

        FileSnapshot newestAfter = file.newestAfterTurn == null ? null
                : loadSnapshot(file.newestAfterTurn.id(), file.newestAfterPath, ChangeLogDao.KIND_AFTER);

        FileChangeStatus fileStatus = created ? FileChangeStatus.CREATED_IN_RANGE
                : !file.currentPath.equals(file.originalPath)
                ? FileChangeStatus.MOVED_IN_RANGE : FileChangeStatus.EXISTING;

        return new FileChangePreview(file.currentPath, fileStatus,
                file.currentPath.equals(file.originalPath) ? null : file.originalPath,
                manualDrift,
                buildStructureRows(rowBaseline, current, realDiff, file.attribution),
                buildRules(rowBaseline, current, realDiff, file.attribution, scope, beforeScope),
                buildStructuralChanges(rowBaseline.definition(), current.definition(),
                        newestAfter == null ? null : newestAfter.definition(), scope));
    }

    private FileChangePreview buildDeletedFile(LogicalFile file) throws Exception {
        FileSnapshot baseline = loadSnapshot(file.earliestBeforeTurn.id(), file.earliestBeforePath,
                ChangeLogDao.KIND_BEFORE);
        if (baseline == null) {
            throw new RuntimeException("before-snapshot missing for " + file.earliestBeforePath);
        }
        InScopeElements beforeScope = new InScopeElements(
                typedElements(baseline.elements()), List.of(), snapshotService.listProducts());
        FileSnapshot empty = new FileSnapshot(file.currentPath, List.of(), List.of(), List.of(), null);
        TurnFileDiff diff = TurnDiffCalculator.diff(baseline, empty);

        List<StructureRow> structure = new ArrayList<>();
        for (StructureRow row : buildStructureRows(baseline, empty, diff, file.attribution)) {
            structure.add(new StructureRow(row.id(), row.name(), row.parentId(), row.kind(),
                    ChangeRowStatus.REMOVED, row.changedProps(), row.depth()));
        }
        List<RulePreview> rules = new ArrayList<>();
        for (Rule rule : baseline.rules()) {
            rules.add(new RulePreview(rule.id(), ChangeRowStatus.REMOVED, gloss(rule, beforeScope),
                    renderRule(rule, beforeScope), null));
        }
        List<StructuralRulePreview> structuralRules = new ArrayList<>();
        DefinitionInfo definition = baseline.definition();
        if (definition != null) {
            for (var entry : definition.basedOn()) {
                structuralRules.add(new StructuralRulePreview(StructuralRuleType.BASED_ON,
                        relatedName(beforeScope, entry.basedOnId()), ChangeRowStatus.REMOVED, null));
            }
            for (var entry : definition.influences()) {
                structuralRules.add(new StructuralRulePreview(StructuralRuleType.INFLUENCES,
                        relatedName(beforeScope, entry.influenceeId()), ChangeRowStatus.REMOVED, null));
            }
            for (var entry : definition.consistsOf()) {
                structuralRules.add(new StructuralRulePreview(StructuralRuleType.CONSISTS_OF,
                        relatedName(beforeScope, entry.consistsOfId()), ChangeRowStatus.REMOVED,
                        entry.cardinality() == null ? null : String.valueOf(entry.cardinality())));
            }
        }
        return new FileChangePreview(file.currentPath, FileChangeStatus.DELETED_IN_RANGE,
                file.currentPath.equals(file.originalPath) ? null : file.originalPath,
                false, structure, rules, structuralRules);
    }

    private List<StructureRow> buildStructureRows(FileSnapshot baseline, FileSnapshot current,
                                                  TurnFileDiff diff, Attribution attribution) {
        Map<String, Map<String, Object>> currentById = elementsById(current.elements());
        Map<String, Map<String, Object>> baselineById = elementsById(baseline.elements());
        Set<String> added = new HashSet<>(diff.addedElementIds());
        Set<String> changed = new HashSet<>(diff.changedElementIds());
        Set<String> removed = new HashSet<>(diff.removedElementIds());

        Map<String, List<String>> childrenByParent = new LinkedHashMap<>();
        Set<String> known = new HashSet<>();
        known.addAll(currentById.keySet());
        known.addAll(removed);
        for (Map.Entry<String, Map<String, Object>> entry : currentById.entrySet()) {
            String parent = normalizedParent(entry.getValue(), known);
            childrenByParent.computeIfAbsent(parent, k -> new ArrayList<>()).add(entry.getKey());
        }
        for (String id : removed) {
            Map<String, Object> element = baselineById.get(id);
            if (element == null) {
                continue;
            }
            String parent = normalizedParent(element, known);
            childrenByParent.computeIfAbsent(parent, k -> new ArrayList<>()).add(id);
        }

        List<StructureRow> rows = new ArrayList<>();
        appendRows(rows, childrenByParent, currentById, baselineById, added, changed, removed,
                diff, attribution, null, 0);
        return rows;
    }

    private void appendRows(List<StructureRow> rows, Map<String, List<String>> childrenByParent,
                            Map<String, Map<String, Object>> currentById,
                            Map<String, Map<String, Object>> baselineById,
                            Set<String> added, Set<String> changed, Set<String> removed,
                            TurnFileDiff diff, Attribution attribution, String parentId, int depth) {
        for (String id : childrenByParent.getOrDefault(parentId, List.of())) {
            Map<String, Object> element = currentById.containsKey(id) ? currentById.get(id) : baselineById.get(id);
            ChangeRowStatus status;
            if (removed.contains(id)) {
                status = attribution.removedElements.contains(id) ? ChangeRowStatus.REMOVED : ChangeRowStatus.MANUAL;
            } else if (added.contains(id)) {
                status = attribution.addedElements.contains(id) ? ChangeRowStatus.ADDED : ChangeRowStatus.MANUAL;
            } else if (changed.contains(id)) {
                status = attribution.changedElements.contains(id) ? ChangeRowStatus.CHANGED : ChangeRowStatus.MANUAL;
            } else {
                status = ChangeRowStatus.UNCHANGED;
            }
            List<PropChange> props = diff.changedProps().getOrDefault(id, List.of());
            rows.add(new StructureRow(id,
                    stringValue(element, "name"),
                    stringValue(element, "parentId"),
                    rowKind(stringValue(element, "type")),
                    status, props, depth));
            appendRows(rows, childrenByParent, currentById, baselineById, added, changed, removed,
                    diff, attribution, id, depth + 1);
        }
    }

    private List<RulePreview> buildRules(FileSnapshot baseline, FileSnapshot current, TurnFileDiff diff,
                                         Attribution attribution, InScopeElements scope,
                                         InScopeElements beforeScope) {
        Map<String, Rule> baselineById = new LinkedHashMap<>();
        for (Rule rule : baseline.rules()) {
            baselineById.put(rule.id(), rule);
        }
        Set<String> currentIds = new HashSet<>();
        for (Rule rule : current.rules()) {
            currentIds.add(rule.id());
        }

        Map<String, Deque<String>> removedByContent = new HashMap<>();
        for (Rule rule : baseline.rules()) {
            if (!currentIds.contains(rule.id())) {
                removedByContent.computeIfAbsent(TurnDiffCalculator.ruleContentKey(rule),
                        key -> new ArrayDeque<>()).add(rule.id());
            }
        }
        Map<String, String> recreatedTwinIds = new LinkedHashMap<>();
        Set<String> recreatedCurrentIds = new HashSet<>();
        for (Rule rule : current.rules()) {
            if (baselineById.containsKey(rule.id())) {
                continue;
            }
            Deque<String> matches = removedByContent.get(TurnDiffCalculator.ruleContentKey(rule));
            if (matches != null && !matches.isEmpty()) {
                recreatedTwinIds.put(matches.removeFirst(), rule.id());
                recreatedCurrentIds.add(rule.id());
            }
        }

        List<Rule> display = new ArrayList<>(current.rules());
        int anchorIndex = -1;
        for (Rule baselineRule : baseline.rules()) {
            int index = indexOfRule(display, baselineRule.id());
            if (index >= 0) {
                anchorIndex = index;
                continue;
            }
            String twinId = recreatedTwinIds.get(baselineRule.id());
            if (twinId != null) {
                int twinIndex = indexOfRule(display, twinId);
                if (twinIndex >= 0) {
                    anchorIndex = twinIndex;
                }
                continue;
            }
            display.add(anchorIndex + 1, baselineRule);
            anchorIndex = anchorIndex + 1;
        }

        Set<String> changedIds = new HashSet<>(diff.changedRuleIds());
        List<RulePreview> rules = new ArrayList<>(display.size());
        for (Rule rule : display) {
            boolean inCurrent = currentIds.contains(rule.id());
            boolean inBaseline = baselineById.containsKey(rule.id());
            ChangeRowStatus status;
            RenderedRule rendered = null;
            RenderedRule renderedBefore = null;
            if (!inCurrent) {
                status = attribution.removedRules.contains(rule.id())
                        ? ChangeRowStatus.REMOVED : ChangeRowStatus.MANUAL;
                rendered = renderRule(rule, beforeScope);
            } else if (!inBaseline) {
                status = recreatedCurrentIds.contains(rule.id()) ? ChangeRowStatus.UNCHANGED
                        : attribution.addedRules.contains(rule.id()) ? ChangeRowStatus.ADDED : ChangeRowStatus.MANUAL;
                rendered = renderRule(rule, scope);
            } else if (changedIds.contains(rule.id())) {
                status = attribution.changedRules.contains(rule.id())
                        ? ChangeRowStatus.CHANGED : ChangeRowStatus.MANUAL;
                rendered = renderRule(rule, scope);
                renderedBefore = renderRule(baselineById.get(rule.id()), beforeScope);
            } else {
                status = ChangeRowStatus.UNCHANGED;
                rendered = renderRule(rule, scope);
            }
            InScopeElements glossScope = inCurrent ? scope : beforeScope;
            rules.add(new RulePreview(rule.id(), status, gloss(rule, glossScope), rendered, renderedBefore));
        }
        return rules;
    }

    private List<StructuralRulePreview> buildStructuralChanges(DefinitionInfo baseline,
                                                               DefinitionInfo current,
                                                               DefinitionInfo newestAfter,
                                                               InScopeElements scope) {
        List<StructuralRulePreview> changes = new ArrayList<>();
        DefinitionInfo base = baseline == null
                ? new DefinitionInfo(List.of(), List.of(), List.of())
                : baseline;
        DefinitionInfo live = current == null
                ? new DefinitionInfo(List.of(), List.of(), List.of())
                : current;

        Set<String> baseBasedOn = new LinkedHashSet<>();
        base.basedOn().forEach(entry -> baseBasedOn.add(entry.basedOnId()));
        Set<String> liveBasedOn = new LinkedHashSet<>();
        live.basedOn().forEach(entry -> liveBasedOn.add(entry.basedOnId()));
        Set<String> afterBasedOn = new LinkedHashSet<>();
        if (newestAfter != null) {
            newestAfter.basedOn().forEach(entry -> afterBasedOn.add(entry.basedOnId()));
        }
        appendIdSetChanges(changes, StructuralRuleType.BASED_ON, baseBasedOn, liveBasedOn,
                newestAfter == null ? null : afterBasedOn, scope);

        Set<String> baseInfluences = new LinkedHashSet<>();
        base.influences().forEach(entry -> baseInfluences.add(entry.influenceeId()));
        Set<String> liveInfluences = new LinkedHashSet<>();
        live.influences().forEach(entry -> liveInfluences.add(entry.influenceeId()));
        Set<String> afterInfluences = new LinkedHashSet<>();
        if (newestAfter != null) {
            newestAfter.influences().forEach(entry -> afterInfluences.add(entry.influenceeId()));
        }
        appendIdSetChanges(changes, StructuralRuleType.INFLUENCES, baseInfluences, liveInfluences,
                newestAfter == null ? null : afterInfluences, scope);

        Map<String, ConsistsOfEntry> baseConsists = new LinkedHashMap<>();
        base.consistsOf().forEach(entry -> baseConsists.put(entry.consistsOfId(), entry));
        Map<String, ConsistsOfEntry> liveConsists = new LinkedHashMap<>();
        live.consistsOf().forEach(entry -> liveConsists.put(entry.consistsOfId(), entry));
        Map<String, ConsistsOfEntry> afterConsists = new LinkedHashMap<>();
        if (newestAfter != null) {
            newestAfter.consistsOf().forEach(entry -> afterConsists.put(entry.consistsOfId(), entry));
        }
        Set<String> consistIds = new LinkedHashSet<>();
        consistIds.addAll(liveConsists.keySet());
        consistIds.addAll(baseConsists.keySet());
        for (String id : consistIds) {
            ConsistsOfEntry baseEntry = baseConsists.get(id);
            ConsistsOfEntry liveEntry = liveConsists.get(id);
            ChangeRowStatus status;
            if (baseEntry == null) {
                status = newestAfter == null || afterConsists.containsKey(id)
                        ? ChangeRowStatus.ADDED : ChangeRowStatus.MANUAL;
            } else if (liveEntry == null) {
                status = newestAfter == null || !afterConsists.containsKey(id)
                        ? ChangeRowStatus.REMOVED : ChangeRowStatus.MANUAL;
            } else if (!Objects.equals(baseEntry, liveEntry)) {
                status = newestAfter == null || Objects.equals(afterConsists.get(id), liveEntry)
                        ? ChangeRowStatus.CHANGED : ChangeRowStatus.MANUAL;
            } else {
                status = ChangeRowStatus.UNCHANGED;
            }
            ConsistsOfEntry detailSource = liveEntry != null ? liveEntry : baseEntry;
            changes.add(new StructuralRulePreview(StructuralRuleType.CONSISTS_OF, relatedName(scope, id), status,
                    detailSource.cardinality() == null ? null : String.valueOf(detailSource.cardinality())));
        }
        return changes;
    }

    private void appendIdSetChanges(List<StructuralRulePreview> changes, StructuralRuleType type,
                                    Set<String> base, Set<String> live, Set<String> after,
                                    InScopeElements scope) {
        Set<String> ids = new LinkedHashSet<>();
        ids.addAll(live);
        ids.addAll(base);
        for (String id : ids) {
            ChangeRowStatus status;
            if (!base.contains(id)) {
                status = after == null || after.contains(id) ? ChangeRowStatus.ADDED : ChangeRowStatus.MANUAL;
            } else if (!live.contains(id)) {
                status = after == null || !after.contains(id) ? ChangeRowStatus.REMOVED : ChangeRowStatus.MANUAL;
            } else {
                status = ChangeRowStatus.UNCHANGED;
            }
            changes.add(new StructuralRulePreview(type, relatedName(scope, id), status, null));
        }
    }

    private String relatedName(InScopeElements scope, String productId) {
        ProductEntry product = scope.productById(productId);
        return product != null && product.name() != null ? product.name() : productId;
    }

    private RenderedRule renderRule(Rule rule, InScopeElements scope) {
        return new RenderedRule(rule.id(), rule,
                ruleSerializationService.renderRuleExpression(rule, scope),
                gloss(rule, scope),
                metadata(rule, scope));
    }

    private String gloss(Rule rule, InScopeElements scope) {
        try {
            return ruleGlossRenderer.glossRule(rule, scope);
        } catch (RuntimeException e) {
            return "";
        }
    }

    private Map<String, ElementMeta> metadata(Rule rule, InScopeElements scope) {
        Map<String, ElementMeta> metadata = new LinkedHashMap<>();
        if (rule.nodeDetails() == null) {
            return metadata;
        }
        for (NodeDetail detail : rule.nodeDetails()) {
            for (String ref : new String[]{detail.refId(), detail.minuendId(), detail.subtrahendId(),
                    detail.dividendId(), detail.divisorId()}) {
                if (ref == null || metadata.containsKey(ref)) {
                    continue;
                }
                Element element = scope.elementById(ref);
                if (element != null) {
                    Element parent = element.parentId() == null ? null : scope.elementById(element.parentId());
                    metadata.put(ref, new ElementMeta(element.name(),
                            parent == null ? null : parent.name(), metaKind(element.type())));
                    continue;
                }
                ProductEntry product = scope.productById(ref);
                if (product != null) {
                    metadata.put(ref, new ElementMeta(product.name(), null,
                            "KNOWLEDGE_MODULE".equals(product.type()) ? "MODULE" : "PRODUCT"));
                }
            }
        }
        return metadata;
    }

    private FileSnapshot loadSnapshot(String turnId, String path, String kind) throws Exception {
        Optional<String> structureJson = dao.loadSnapshotJson(turnId, path, kind, ChangeLogDao.DOMAIN_STRUCTURE);
        Optional<String> rulesJson = dao.loadSnapshotJson(turnId, path, kind, ChangeLogDao.DOMAIN_RULES);
        Optional<String> definitionJson = dao.loadSnapshotJson(
                turnId,
                path,
                kind,
                ChangeLogDao.DOMAIN_STRUCTURAL_RULES);
        if (structureJson.isEmpty() && rulesJson.isEmpty()) {
            return null;
        }
        return SnapshotCodec.parse(path, structureJson.orElse(null), rulesJson.orElse(null),
                definitionJson.orElse(null));
    }

    private JsonNode parse(String json) {
        if (json == null || json.isBlank()) {
            return mapper.missingNode();
        }
        try {
            return mapper.readTree(json);
        } catch (Exception e) {
            return mapper.missingNode();
        }
    }

    private static void addAll(Set<String> target, JsonNode array) {
        if (array.isArray()) {
            for (JsonNode id : array) {
                if (id.isTextual()) {
                    target.add(id.asText());
                }
            }
        }
    }

    private static Map<String, Map<String, Object>> elementsById(List<Map<String, Object>> elements) {
        Map<String, Map<String, Object>> byId = new LinkedHashMap<>();
        if (elements != null) {
            for (Map<String, Object> element : elements) {
                Object id = element.get("id");
                if (id != null) {
                    byId.put(id.toString(), element);
                }
            }
        }
        return byId;
    }

    private static List<Element> typedElements(List<Map<String, Object>> elements) {
        List<Element> typed = new ArrayList<>();
        if (elements == null) {
            return typed;
        }
        for (Map<String, Object> element : elements) {
            List<String> traits = new ArrayList<>();
            if (element.get("traits") instanceof List<?> rawTraits) {
                for (Object trait : rawTraits) {
                    if (trait != null) {
                        traits.add(trait.toString());
                    }
                }
            }
            typed.add(new Element(
                    stringValue(element, "id"),
                    stringValue(element, "name"),
                    stringValue(element, "parentId"),
                    traits,
                    stringValue(element, "type"),
                    stringValue(element, "cardinality"),
                    stringValue(element, "linkedQuantity")));
        }
        return typed;
    }

    private static String normalizedParent(Map<String, Object> element, Set<String> knownIds) {
        String parent = stringValue(element, "parentId");
        return parent != null && knownIds.contains(parent) ? parent : null;
    }

    private static String stringValue(Map<String, Object> element, String key) {
        Object value = element == null ? null : element.get(key);
        return value == null ? null : value.toString();
    }

    private static int indexOfRule(List<Rule> rules, String id) {
        for (int i = 0; i < rules.size(); i++) {
            if (Objects.equals(rules.get(i).id(), id)) {
                return i;
            }
        }
        return -1;
    }

    private static StructureRowKind rowKind(String type) {
        if ("ProductStructureFolder".equals(type)) {
            return StructureRowKind.FOLDER;
        }
        if ("ProductStructureCharacteristic".equals(type)) {
            return StructureRowKind.ATTRIBUTE;
        }
        if (type != null && type.contains("Variable")) {
            return StructureRowKind.VARIABLE;
        }
        return StructureRowKind.FEATURE;
    }

    private static String metaKind(String type) {
        if ("ProductStructureFeature".equals(type)) {
            return "FEATURE";
        }
        if ("ProductStructureFolder".equals(type)) {
            return "FOLDER";
        }
        if (type != null && type.contains("Variable")) {
            return "VARIABLE";
        }
        return "CHARACTERISTIC";
    }
}
