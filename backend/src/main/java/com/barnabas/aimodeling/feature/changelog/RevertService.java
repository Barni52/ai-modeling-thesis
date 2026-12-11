package com.barnabas.aimodeling.feature.changelog;

import com.barnabas.aimodeling.chat.cancel.TurnRegistry;
import com.barnabas.aimodeling.feature.file.MerlinFileService;
import com.barnabas.aimodeling.feature.product.MerlinProductStructureService;
import com.barnabas.aimodeling.feature.rule.MerlinRuleService;
import com.barnabas.aimodeling.feature.structuralrule.MerlinDefinitionService;
import com.barnabas.aimodeling.feature.workspace.MerlinFolderService;
import com.barnabas.aimodeling.feature.workspace.MerlinTabService;
import com.barnabas.aimodeling.model.changelog.ChangeTurnStatus;
import com.barnabas.aimodeling.model.changelog.api.RevertFailure;
import com.barnabas.aimodeling.model.changelog.api.RevertOutcome;
import com.barnabas.aimodeling.model.changelog.api.RevertResult;
import com.barnabas.aimodeling.model.changelog.journal.ChangeRow;
import com.barnabas.aimodeling.model.changelog.journal.FileSnapshot;
import com.barnabas.aimodeling.model.changelog.journal.TurnRow;
import com.barnabas.aimodeling.model.product.ProductEntry;
import com.barnabas.aimodeling.model.rule.NodeDetail;
import com.barnabas.aimodeling.model.rule.Rule;
import com.barnabas.aimodeling.model.rule.RuleGroup;
import com.barnabas.aimodeling.model.rule.RulesResponse;
import com.barnabas.aimodeling.model.structuralrule.BasedOnEntry;
import com.barnabas.aimodeling.model.structuralrule.ConsistsOfEntry;
import com.barnabas.aimodeling.model.structuralrule.DefinitionInfo;
import com.barnabas.aimodeling.model.structuralrule.InfluenceEntry;
import com.barnabas.aimodeling.platform.merlin.context.MerlinContext;
import com.barnabas.aimodeling.platform.merlin.context.MerlinContextFactory;
import com.barnabas.aimodeling.platform.merlin.context.MerlinContextHolder;
import com.barnabas.aimodeling.platform.sse.ProgressEvent;
import com.barnabas.aimodeling.platform.sse.ProgressPublisher;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.memory.chat.ChatMemoryProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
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
public class RevertService {

    private static final Logger log = LoggerFactory.getLogger(RevertService.class);

    private final ChangeLogDao dao;
    private final TurnRegistry turnRegistry;
    private final MerlinContextFactory merlinContextFactory;
    private final MerlinFileService fileService;
    private final MerlinFolderService folderService;
    private final MerlinProductStructureService productStructureService;
    private final MerlinRuleService ruleService;
    private final MerlinTabService tabService;
    private final MerlinDefinitionService definitionService;
    private final ChangeQueryService changeQueryService;
    private final ChatMemoryProvider chatMemoryProvider;
    private final ProgressPublisher progressPublisher;
    private final SnapshotService snapshotService;
    private final ObjectMapper mapper = new ObjectMapper();

    public RevertService(ChangeLogDao dao,
                         TurnRegistry turnRegistry,
                         MerlinContextFactory merlinContextFactory,
                         MerlinFileService fileService,
                         MerlinFolderService folderService,
                         MerlinProductStructureService productStructureService,
                         MerlinRuleService ruleService,
                         MerlinTabService tabService,
                         MerlinDefinitionService definitionService,
                         ChangeQueryService changeQueryService,
                         ChatMemoryProvider chatMemoryProvider,
                         ProgressPublisher progressPublisher,
                         SnapshotService snapshotService) {
        this.dao = dao;
        this.turnRegistry = turnRegistry;
        this.merlinContextFactory = merlinContextFactory;
        this.fileService = fileService;
        this.folderService = folderService;
        this.productStructureService = productStructureService;
        this.ruleService = ruleService;
        this.tabService = tabService;
        this.definitionService = definitionService;
        this.changeQueryService = changeQueryService;
        this.chatMemoryProvider = chatMemoryProvider;
        this.progressPublisher = progressPublisher;
        this.snapshotService = snapshotService;
    }

    public RevertResult revert(String workspaceId, String anchorTurnId) {
        TurnRow anchor = dao.findTurn(anchorTurnId).orElse(null);
        if (anchor == null || !workspaceId.equals(anchor.workspaceId())) {
            throw new PreviewConflictException("unknown_anchor", anchorTurnId);
        }
        List<TurnRow> covered = dao.listTurnsFrom(workspaceId, anchorTurnId).stream()
                .filter(turn -> turn.status() != ChangeTurnStatus.REVERTED)
                .toList();
        if (covered.isEmpty()) {
            throw new PreviewConflictException("nothing_to_revert", anchorTurnId);
        }
        for (TurnRow turn : covered) {
            if (turn.status() == ChangeTurnStatus.BARRIER) {
                throw new PreviewConflictException(
                        turn.barrierReason() != null ? turn.barrierReason() : "barrier", turn.id());
            }
            if (changeQueryService.needsBeforeSnapshots(turn.id()) && !dao.hasBeforeSnapshots(turn.id())) {
                throw new PreviewConflictException("snapshots_expired", turn.id());
            }
        }

        MerlinContext ctx = merlinContextFactory.create(workspaceId);
        if (!turnRegistry.tryBegin(workspaceId, ctx)) {
            throw new PreviewConflictException("turn_active", null);
        }
        List<RevertFailure> failures = new ArrayList<>();
        try {
            MerlinContextHolder.set(ctx);
            try {
                failures.addAll(executeRevert(covered));
            } finally {
                MerlinContextHolder.clear();
            }
        } finally {
            turnRegistry.end(workspaceId, ctx);
        }

        if (failures.isEmpty()) {
            for (TurnRow turn : covered) {
                dao.updateTurnStatus(turn.id(), ChangeTurnStatus.REVERTED, null);
            }
            appendNotice(workspaceId, covered.size(), anchor.promptSnippet());
            publish(workspaceId, "workspace.refresh");
            publish(workspaceId, "changes.updated");
            return new RevertResult(RevertOutcome.REVERTED, List.of(), changeQueryService.listTurns(workspaceId));
        }
        for (TurnRow turn : covered) {
            dao.updateTurnStatus(turn.id(), ChangeTurnStatus.REVERT_FAILED, turn.barrierReason());
        }
        publish(workspaceId, "workspace.refresh");
        publish(workspaceId, "changes.updated");
        return new RevertResult(RevertOutcome.FAILED, failures, changeQueryService.listTurns(workspaceId));
    }

    private List<RevertFailure> executeRevert(List<TurnRow> covered) {
        List<RevertFailure> failures = new ArrayList<>();
        List<Move> moves = collectMoves(covered);
        Set<String> createdFiles = collectCreatedFiles(covered);
        Map<String, Baseline> baselines = collectBaselines(covered, moves, createdFiles);
        Map<String, String> deletedFileTypes = collectDeletedFileTypes(covered);

        failures.addAll(unwindMoves(moves));
        failures.addAll(deleteCreatedFiles(createdFiles));

        Set<String> existing;
        try {
            existing = new HashSet<>(snapshotService.listRuletreePaths());
        } catch (RuntimeException e) {
            failures.add(new RevertFailure(null, "workspace listing failed: " + e.getMessage()));
            return failures;
        }
        Set<String> restoredPaths = new LinkedHashSet<>();
        for (Baseline baseline : baselines.values()) {
            if (existing.contains(baseline.currentPath)) {
                continue;
            }
            try {
                restoreFileShell(baseline.currentPath, deletedFileTypes.get(baseline.currentPath));
                restoredPaths.add(baseline.currentPath);
            } catch (RuntimeException e) {
                log.warn("Re-creating {} failed: {}", baseline.currentPath, e.toString());
                failures.add(new RevertFailure(baseline.currentPath, "re-create failed: " + e.getMessage()));
            }
        }

        Set<String> structureDone = new HashSet<>();
        for (Baseline baseline : baselines.values()) {
            if (!existing.contains(baseline.currentPath) && !restoredPaths.contains(baseline.currentPath)) {
                continue;
            }
            try {
                reconcileStructurePhase(baseline);
                structureDone.add(baseline.currentPath);
            } catch (Exception e) {
                log.warn("Structure revert of {} failed: {}", baseline.currentPath, e.toString());
                failures.add(new RevertFailure(baseline.currentPath, e.toString()));
            }
        }

        Map<String, String> productRemap = buildProductRemap(covered, restoredPaths);
        for (Baseline baseline : baselines.values()) {
            if (!structureDone.contains(baseline.currentPath)) {
                continue;
            }
            try {
                reconcileRulesPhase(baseline, productRemap);
            } catch (Exception e) {
                log.warn("Rules revert of {} failed: {}", baseline.currentPath, e.toString());
                failures.add(new RevertFailure(baseline.currentPath, e.toString()));
            }
        }
        return failures;
    }

    private void restoreFileShell(String path, String fileType) {
        String[] segments = path.split("/");
        StringBuilder folder = new StringBuilder(segments[0]);
        for (int i = 1; i < segments.length - 1; i++) {
            folder.append("/").append(segments[i]);
            try {
                folderService.createFolder(folder.toString());
            } catch (RuntimeException ignored) {
            }
        }
        fileService.createFile(path, fileType != null ? fileType : "PRODUCT");
    }

    private Map<String, String> collectDeletedFileTypes(List<TurnRow> covered) {
        Map<String, String> types = new LinkedHashMap<>();
        for (TurnRow turn : covered) {
            for (ChangeRow change : dao.listChanges(turn.id())) {
                JsonNode summary = parse(change.summaryJson());
                String fileType = summary.path("fileType").asText(null);
                if ("DELETE_FILE".equals(summary.path("fileOp").asText(null))
                        && fileType != null && change.filePath() != null) {
                    types.putIfAbsent(change.filePath(), fileType);
                }
            }
        }
        return types;
    }

    private Map<String, String> buildProductRemap(List<TurnRow> covered, Set<String> restoredPaths) {
        if (restoredPaths.isEmpty()) {
            return Map.of();
        }
        List<ProductEntry> oldProducts = loadProductsSnapshot(covered);
        if (oldProducts.isEmpty()) {
            return Map.of();
        }
        Map<String, String> liveIdByPath = new HashMap<>();
        for (ProductEntry product : snapshotService.listProducts()) {
            if (product.location() != null && product.id() != null) {
                liveIdByPath.put(toRuletreePath(product.location()), product.id());
            }
        }
        Map<String, String> remap = new LinkedHashMap<>();
        for (ProductEntry product : oldProducts) {
            if (product.location() == null || product.id() == null) {
                continue;
            }
            String path = toRuletreePath(product.location());
            if (!restoredPaths.contains(path)) {
                continue;
            }
            String newId = liveIdByPath.get(path);
            if (newId != null && !newId.equals(product.id())) {
                remap.put(product.id(), newId);
            }
        }
        return remap;
    }

    private List<ProductEntry> loadProductsSnapshot(List<TurnRow> covered) {
        for (TurnRow turn : covered) {
            Optional<String> json = dao.loadSnapshotJson(turn.id(), ChangeLogDao.WORKSPACE_PATH,
                    ChangeLogDao.KIND_BEFORE, ChangeLogDao.DOMAIN_PRODUCTS);
            if (json.isEmpty()) {
                continue;
            }
            try {
                return mapper.readValue(json.get(),
                        mapper.getTypeFactory().constructCollectionType(List.class, ProductEntry.class));
            } catch (Exception e) {
                log.warn("Could not parse products snapshot of turn {}: {}", turn.id(), e.toString());
            }
        }
        return List.of();
    }

    private static String toRuletreePath(String location) {
        int slash = location.lastIndexOf('/');
        String fileName = slash >= 0 ? location.substring(slash + 1) : location;
        return fileName.contains(".") ? location : location + ".ruletree";
    }

    private record Move(long startedAt, int seq, String source, String destination, boolean folder) {
    }

    private static final class Baseline {
        String currentPath;
        TurnRow turn;
        String pathAtTurn;

        Baseline(String currentPath, TurnRow turn, String pathAtTurn) {
            this.currentPath = currentPath;
            this.turn = turn;
            this.pathAtTurn = pathAtTurn;
        }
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
        moves.sort(Comparator.comparingLong(Move::startedAt).thenComparingInt(Move::seq));
        return moves;
    }

    private Set<String> collectCreatedFiles(List<TurnRow> covered) {
        Set<String> created = new LinkedHashSet<>();
        for (TurnRow turn : covered) {
            for (ChangeRow change : dao.listChanges(turn.id())) {
                JsonNode summary = parse(change.summaryJson());
                if ("CREATE_FILE".equals(summary.path("fileOp").asText(null))
                        && "ok".equals(change.status())
                        && change.filePath() != null) {
                    created.add(change.filePath());
                }
            }
        }
        return created;
    }

    private Map<String, Baseline> collectBaselines(List<TurnRow> covered, List<Move> moves,
                                                   Set<String> createdFiles) {
        Map<String, Baseline> baselines = new LinkedHashMap<>();
        for (TurnRow turn : covered) {
            for (var row : dao.listSnapshots(turn.id(), ChangeLogDao.KIND_BEFORE)) {
                if (!ChangeLogDao.DOMAIN_STRUCTURE.equals(row.domain())
                        || ChangeLogDao.WORKSPACE_PATH.equals(row.filePath())) {
                    continue;
                }
                String currentPath = bridge(moves, row.filePath(), turn.startedAt());
                if (createdFiles.contains(row.filePath()) || createdFiles.contains(currentPath)) {
                    continue;
                }
                baselines.putIfAbsent(currentPath, new Baseline(currentPath, turn, row.filePath()));
            }
        }
        return baselines;
    }

    private static String bridge(List<Move> moves, String path, long fromStartedAt) {
        for (Move move : moves) {
            if (move.startedAt() <= fromStartedAt) {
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

    private List<RevertFailure> unwindMoves(List<Move> moves) {
        List<RevertFailure> failures = new ArrayList<>();
        for (int i = moves.size() - 1; i >= 0; i--) {
            Move move = moves.get(i);
            try {
                if (move.folder()) {
                    folderService.moveFolder(move.destination(), move.source());
                } else {
                    fileService.moveFile(move.destination(), move.source());
                }
            } catch (RuntimeException e) {
                log.warn("Undoing move {} -> {} failed: {}", move.destination(), move.source(), e.toString());
                failures.add(new RevertFailure(move.destination(), "move back failed: " + e.getMessage()));
            }
        }
        return failures;
    }

    private List<RevertFailure> deleteCreatedFiles(Set<String> createdFiles) {
        List<RevertFailure> failures = new ArrayList<>();
        for (String path : createdFiles) {
            try {
                if (!fileService.fileExists(path)) {
                    continue;
                }
                deleteFileWithRetry(path);
            } catch (RuntimeException e) {
                log.warn("Deleting created file {} failed: {}", path, e.toString());
                failures.add(new RevertFailure(path, "delete failed: " + e.getMessage()));
            }
        }
        return failures;
    }

    private void deleteFileWithRetry(String path) {
        try {
            fileService.deleteFile(path);
        } catch (RuntimeException first) {
            try {
                fileService.openFile(path);
                fileService.saveFile();
                fileService.closeFile();
            } catch (RuntimeException ignored) {
                throw first;
            }
            fileService.deleteFile(path);
        }
    }

    private void reconcileStructurePhase(Baseline baseline) throws Exception {
        FileSnapshot target = loadSnapshot(baseline.turn.id(), baseline.pathAtTurn);
        if (target == null) {
            throw new RuntimeException("before-snapshot missing for " + baseline.pathAtTurn);
        }
        MerlinContext ctx = MerlinContextHolder.get();
        String savedEditingId = ctx.getEditingId();
        var savedEntityType = ctx.getEntityType();
        String savedTabId = ctx.getTabId();
        try {
            String editingId = fileService.openFile(baseline.currentPath);
            try {
                reconcileStructure(target);
                productStructureService.saveProduct();
            } finally {
                fileService.closeFile(editingId);
            }
        } finally {
            ctx.setEditingId(savedEditingId);
            ctx.setEntityType(savedEntityType);
            ctx.setTabId(savedTabId);
        }
    }

    private void reconcileRulesPhase(Baseline baseline, Map<String, String> productRemap) throws Exception {
        FileSnapshot loaded = loadSnapshot(baseline.turn.id(), baseline.pathAtTurn);
        if (loaded == null) {
            throw new RuntimeException("before-snapshot missing for " + baseline.pathAtTurn);
        }
        FileSnapshot target = remapSnapshot(loaded, productRemap);
        MerlinContext ctx = MerlinContextHolder.get();
        String savedEditingId = ctx.getEditingId();
        var savedEntityType = ctx.getEntityType();
        String savedTabId = ctx.getTabId();
        try {
            String editingId = fileService.openFile(baseline.currentPath);
            try {
                reconcileRules(target);
                reconcileRuleOrder(target);
                reconcileGroups(target);
                reconcileDefinition(target);
                productStructureService.saveProduct();
            } finally {
                fileService.closeFile(editingId);
            }
        } finally {
            ctx.setEditingId(savedEditingId);
            ctx.setEntityType(savedEntityType);
            ctx.setTabId(savedTabId);
        }
    }

    private FileSnapshot remapSnapshot(FileSnapshot snapshot, Map<String, String> productRemap) {
        if (productRemap.isEmpty()) {
            return snapshot;
        }
        List<Rule> rules = new ArrayList<>(snapshot.rules().size());
        for (Rule rule : snapshot.rules()) {
            rules.add(remapRule(rule, productRemap));
        }
        return new FileSnapshot(snapshot.filePath(), snapshot.elements(), rules, snapshot.groups(),
                remapDefinition(snapshot.definition(), productRemap));
    }

    private static Rule remapRule(Rule rule, Map<String, String> remap) {
        if (rule.nodeDetails() == null) {
            return rule;
        }
        List<NodeDetail> details = new ArrayList<>(rule.nodeDetails().size());
        for (NodeDetail nd : rule.nodeDetails()) {
            details.add(new NodeDetail(nd.id(), nd.type(),
                    mapId(nd.refId(), remap), nd.derivationState(), nd.negated(), nd.optionState(),
                    nd.direction(), mapId(nd.minuendId(), remap), mapId(nd.subtrahendId(), remap),
                    mapId(nd.dividendId(), remap), mapId(nd.divisorId(), remap),
                    nd.connectionSequence(), nd.mode(), nd.value(), nd.valueType(),
                    nd.triggerCondition(), nd.overwriteMode(), nd.neutralElement()));
        }
        return new Rule(rule.id(), rule.nodes(), rule.connections(), rule.disabled(), details);
    }

    private static DefinitionInfo remapDefinition(DefinitionInfo definition, Map<String, String> remap) {
        if (definition == null) {
            return null;
        }
        return new DefinitionInfo(
                definition.basedOn().stream()
                        .map(entry -> new BasedOnEntry(mapId(entry.basedOnId(), remap)))
                        .toList(),
                definition.influences().stream()
                        .map(entry -> new InfluenceEntry(mapId(entry.influenceeId(), remap)))
                        .toList(),
                definition.consistsOf().stream()
                        .map(entry -> new ConsistsOfEntry(mapId(entry.consistsOfId(), remap),
                                entry.automaticBuildOut(), entry.cardinality(), entry.ruleBased()))
                        .toList());
    }

    private static String mapId(String id, Map<String, String> remap) {
        return id == null ? null : remap.getOrDefault(id, id);
    }

    private void reconcileStructure(FileSnapshot target) {
        Map<String, Map<String, Object>> current = elementsById(productStructureService.getRawElements());
        Map<String, Map<String, Object>> wanted = elementsById(target.elements());

        List<String> missing = new ArrayList<>();
        for (String id : wanted.keySet()) {
            if (!current.containsKey(id)) {
                missing.add(id);
            }
        }
        Map<String, Integer> wantedDepths = depthsOf(wanted);
        missing.sort(Comparator.comparingInt(id -> wantedDepths.getOrDefault(id, 0)));
        List<Map<String, Object>> quantityLinkedElements = new ArrayList<>();
        for (String id : missing) {
            Map<String, Object> element = wanted.get(id);
            Map<String, Object> unlinked = new HashMap<>(element);
            if (unlinked.remove("linkedQuantity") != null) {
                quantityLinkedElements.add(element);
            }
            productStructureService.createElementRaw(unlinked);
            productStructureService.updateElementRaw(unlinked);
        }
        for (Map<String, Object> element : quantityLinkedElements) {
            productStructureService.updateElementRaw(element);
        }

        for (Map.Entry<String, Map<String, Object>> entry : wanted.entrySet()) {
            Map<String, Object> currentElement = current.get(entry.getKey());
            if (currentElement != null && !Objects.equals(currentElement, entry.getValue())) {
                productStructureService.updateElementRaw(entry.getValue());
            }
        }

        List<String> extras = new ArrayList<>();
        for (String id : current.keySet()) {
            if (!wanted.containsKey(id)) {
                extras.add(id);
            }
        }
        Map<String, Integer> depths = depthsOf(current);
        extras.sort(Comparator.comparingInt((String id) -> depths.getOrDefault(id, 0)).reversed());
        Set<String> remaining = new HashSet<>(current.keySet());
        for (String id : extras) {
            if (!remaining.contains(id)) {
                continue;
            }
            try {
                productStructureService.deleteElementById(id);
                remaining.remove(id);
            } catch (RuntimeException e) {
                Set<String> refetched = elementsById(productStructureService.getRawElements()).keySet();
                remaining.retainAll(refetched);
                if (remaining.contains(id)) {
                    throw e;
                }
            }
        }
    }

    private void reconcileRules(FileSnapshot target) {
        tabService.fetchTab();
        RulesResponse currentResponse = ruleService.fetchRules();
        List<Rule> currentRules = currentResponse == null || currentResponse.rules() == null
                ? List.of() : currentResponse.rules();

        Map<String, Rule> wantedById = new LinkedHashMap<>();
        for (Rule rule : target.rules()) {
            wantedById.put(rule.id(), rule);
        }
        Map<String, Rule> currentById = new LinkedHashMap<>();
        for (Rule rule : currentRules) {
            currentById.put(rule.id(), rule);
        }

        for (Rule rule : currentRules) {
            if (!wantedById.containsKey(rule.id())) {
                ruleService.deleteRuleById(rule.id());
                currentById.remove(rule.id());
            }
        }

        String lastPresentId = null;
        for (Rule wanted : target.rules()) {
            Rule current = currentById.get(wanted.id());
            if (current == null) {
                ruleService.addRuleAfter(wanted, lastPresentId);
            } else if (!Objects.equals(current, wanted)) {
                ruleService.deleteRuleById(wanted.id());
                ruleService.addRuleAfter(wanted, lastPresentId);
            }
            lastPresentId = wanted.id();
        }
    }

    private void reconcileRuleOrder(FileSnapshot target) {
        if (target.rules().isEmpty()) {
            return;
        }
        RulesResponse response = ruleService.fetchRules();
        List<Rule> live = response == null || response.rules() == null ? List.of() : response.rules();
        List<String> wantedOrder = target.rules().stream().map(Rule::id).toList();
        List<String> liveOrder = live.stream().map(Rule::id).toList();
        if (liveOrder.equals(wantedOrder)) {
            return;
        }
        Map<String, Rule> wantedById = new LinkedHashMap<>();
        for (Rule rule : target.rules()) {
            wantedById.put(rule.id(), rule);
        }
        for (int i = 1; i < wantedOrder.size(); i++) {
            ruleService.deleteRuleById(wantedOrder.get(i));
            ruleService.addRuleAfter(wantedById.get(wantedOrder.get(i)), wantedOrder.get(i - 1));
        }
    }

    private void reconcileGroups(FileSnapshot target) {
        RulesResponse currentResponse = ruleService.fetchRules();
        List<RuleGroup> currentGroups = currentResponse == null || currentResponse.groups() == null
                ? List.of() : currentResponse.groups();

        Map<String, RuleGroup> wantedGroups = new LinkedHashMap<>();
        for (RuleGroup group : target.groups()) {
            wantedGroups.put(group.id(), group);
        }
        Map<String, RuleGroup> liveGroups = new LinkedHashMap<>();
        for (RuleGroup group : currentGroups) {
            liveGroups.put(group.id(), group);
        }
        for (RuleGroup group : currentGroups) {
            if (!wantedGroups.containsKey(group.id())) {
                ruleService.deleteGroupById(group.id());
            }
        }
        for (RuleGroup wanted : target.groups()) {
            RuleGroup live = liveGroups.get(wanted.id());
            if (live == null) {
                ruleService.addGroup(wanted);
            } else if (!Objects.equals(live, wanted)) {
                ruleService.updateGroup(wanted);
            }
        }
    }

    private void reconcileDefinition(FileSnapshot target) {
        DefinitionInfo wanted = target.definition() != null
                ? target.definition()
                : new DefinitionInfo(List.of(), List.of(), List.of());
        DefinitionInfo current = definitionService.getDefinition();
        if (!Objects.equals(current, wanted)) {
            definitionService.replaceDefinition(wanted);
        }
    }

    private FileSnapshot loadSnapshot(String turnId, String path) throws Exception {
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

    private void appendNotice(String workspaceId, int turnCount, String anchorSnippet) {
        try {
            chatMemoryProvider.get(workspaceId)
                    .add(UserMessage.from(RevertNotice.compose(turnCount, anchorSnippet)));
        } catch (RuntimeException e) {
            log.warn("Failed to append revert notice for workspace {}: {}", workspaceId, e.toString());
        }
    }

    private void publish(String workspaceId, String type) {
        try {
            progressPublisher.publish(workspaceId, ProgressEvent.of(type, null));
        } catch (RuntimeException e) {
            log.warn("Failed to publish {} for workspace {}: {}", type, workspaceId, e.toString());
        }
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

    private static Map<String, Integer> depthsOf(Map<String, Map<String, Object>> elements) {
        Map<String, Integer> depths = new HashMap<>();
        for (String id : elements.keySet()) {
            int depth = 0;
            String cursor = id;
            while (cursor != null && depth < elements.size()) {
                Object parent = elements.get(cursor) == null ? null : elements.get(cursor).get("parentId");
                cursor = parent == null ? null : parent.toString();
                if (cursor != null && !elements.containsKey(cursor)) {
                    cursor = null;
                }
                depth++;
            }
            depths.put(id, depth);
        }
        return depths;
    }
}
