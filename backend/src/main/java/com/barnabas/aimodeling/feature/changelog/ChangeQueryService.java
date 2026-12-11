package com.barnabas.aimodeling.feature.changelog;

import com.barnabas.aimodeling.model.changelog.ChangeTurnStatus;
import com.barnabas.aimodeling.model.changelog.api.ChangeMarkersFileEntry;
import com.barnabas.aimodeling.model.changelog.api.ChangeMarkersResponse;
import com.barnabas.aimodeling.model.changelog.api.ChangeTurn;
import com.barnabas.aimodeling.model.changelog.journal.ChangeRow;
import com.barnabas.aimodeling.model.changelog.journal.SnapshotRow;
import com.barnabas.aimodeling.model.changelog.journal.TurnRow;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
public class ChangeQueryService {

    private final ChangeLogDao dao;
    private final ObjectMapper mapper = new ObjectMapper();

    public ChangeQueryService(ChangeLogDao dao) {
        this.dao = dao;
    }

    public List<ChangeTurn> listTurns(String workspaceId) {
        List<TurnRow> turns = dao.listTurns(workspaceId);
        List<ChangeTurn> entries = new ArrayList<>(turns.size());
        boolean blocked = false;
        for (TurnRow turn : turns) {
            List<ChangeRow> changes = dao.listChanges(turn.id());
            List<String> files = new ArrayList<>();
            boolean infoOnly = !changes.isEmpty();
            for (ChangeRow change : changes) {
                boolean changeInfoOnly = isInfoOnly(change.summaryJson());
                if (!changeInfoOnly) {
                    infoOnly = false;
                    if (change.filePath() != null && !files.contains(change.filePath())) {
                        files.add(change.filePath());
                    }
                }
            }
            boolean revertible;
            if (turn.status() == ChangeTurnStatus.REVERTED) {
                revertible = false;
            } else if (blocked) {
                revertible = false;
            } else if (chainOk(turn)) {
                revertible = true;
            } else {
                revertible = false;
                blocked = true;
            }
            entries.add(new ChangeTurn(turn.id(), turn.promptSnippet(), turn.startedAt(),
                    turn.status(), turn.acknowledged(), revertible, turn.barrierReason(),
                    files, infoOnly));
        }
        return entries;
    }

    public ChangeMarkersResponse markers(String workspaceId) {
        Map<String, Set<String>> elementIdsByFile = new LinkedHashMap<>();
        Map<String, Set<String>> ruleIdsByFile = new LinkedHashMap<>();
        for (SnapshotRow row : dao.loadDiffMarkers(workspaceId)) {
            JsonNode payload = parse(row.payloadJson());
            if (ChangeLogDao.DOMAIN_STRUCTURE.equals(row.domain())) {
                Set<String> ids = elementIdsByFile.computeIfAbsent(row.filePath(), k -> new LinkedHashSet<>());
                addAll(ids, payload.path("addedElementIds"));
                addAll(ids, payload.path("changedElementIds"));
            } else if (ChangeLogDao.DOMAIN_RULES.equals(row.domain())) {
                Set<String> ids = ruleIdsByFile.computeIfAbsent(row.filePath(), k -> new LinkedHashSet<>());
                addAll(ids, payload.path("addedRuleIds"));
                addAll(ids, payload.path("changedRuleIds"));
            }
        }
        Set<String> filePaths = new LinkedHashSet<>();
        filePaths.addAll(elementIdsByFile.keySet());
        filePaths.addAll(ruleIdsByFile.keySet());
        List<ChangeMarkersFileEntry> files = new ArrayList<>();
        for (String filePath : filePaths) {
            List<String> elementIds = new ArrayList<>(elementIdsByFile.getOrDefault(filePath, Set.of()));
            List<String> ruleIds = new ArrayList<>(ruleIdsByFile.getOrDefault(filePath, Set.of()));
            if (!elementIds.isEmpty() || !ruleIds.isEmpty()) {
                files.add(new ChangeMarkersFileEntry(filePath, elementIds, ruleIds));
            }
        }
        return new ChangeMarkersResponse(files);
    }

    public void acknowledge(String workspaceId, String upToTurnId) {
        dao.acknowledgeUpTo(workspaceId, upToTurnId);
    }

    private boolean chainOk(TurnRow turn) {
        if (turn.status() != ChangeTurnStatus.TRACKED && turn.status() != ChangeTurnStatus.REVERT_FAILED) {
            return false;
        }
        return !needsBeforeSnapshots(turn.id()) || dao.hasBeforeSnapshots(turn.id());
    }

    boolean needsBeforeSnapshots(String turnId) {
        for (SnapshotRow row : dao.listSnapshots(turnId, ChangeLogDao.KIND_DIFF)) {
            if (!parse(row.payloadJson()).path("createdInTurn").asBoolean(false)) {
                return true;
            }
        }
        return false;
    }

    private boolean isInfoOnly(String summaryJson) {
        return parse(summaryJson).path("infoOnly").asBoolean(false);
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
}
