package com.barnabas.aimodeling.feature.changelog;

import com.barnabas.aimodeling.model.changelog.ChangeTurnStatus;
import com.barnabas.aimodeling.model.changelog.journal.ChangeRow;
import com.barnabas.aimodeling.model.changelog.journal.SnapshotRow;
import com.barnabas.aimodeling.model.changelog.journal.TurnRow;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

@Component
public class ChangeLogDao {

    public static final String KIND_BEFORE = "before";
    public static final String KIND_AFTER = "after";
    public static final String KIND_DIFF = "diff";

    public static final String DOMAIN_STRUCTURE = "structure";
    public static final String DOMAIN_RULES = "rules";
    public static final String DOMAIN_STRUCTURAL_RULES = "structuralrules";
    public static final String DOMAIN_PRODUCTS = "products";
    public static final String WORKSPACE_PATH = "<workspace>";

    private static final String TURN_COLUMNS =
            "id, workspace_id, prompt_snippet, started_at, status, acknowledged, barrier_reason";

    private final JdbcClient jdbc;

    public ChangeLogDao(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public void insertTurn(TurnRow turn) {
        jdbc.sql("""
                INSERT INTO ai_turn (%s)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """.formatted(TURN_COLUMNS))
                .param(turn.id())
                .param(turn.workspaceId())
                .param(turn.promptSnippet())
                .param(turn.startedAt())
                .param(turn.status().dbValue())
                .param(turn.acknowledged() ? 1 : 0)
                .param(turn.barrierReason())
                .update();
    }

    public Optional<TurnRow> findTurn(String turnId) {
        return jdbc.sql("SELECT %s FROM ai_turn WHERE id = ?".formatted(TURN_COLUMNS))
                .param(turnId)
                .query(ChangeLogDao::mapTurn)
                .optional();
    }

    public List<TurnRow> listTurns(String workspaceId) {
        return jdbc.sql("""
                SELECT %s FROM ai_turn
                WHERE workspace_id = ?
                ORDER BY started_at DESC
                """.formatted(TURN_COLUMNS))
                .param(workspaceId)
                .query(ChangeLogDao::mapTurn)
                .list();
    }

    public List<TurnRow> listTurnsFrom(String workspaceId, String anchorTurnId) {
        return jdbc.sql("""
                SELECT %s FROM ai_turn
                WHERE workspace_id = ?
                  AND started_at >= (SELECT started_at FROM ai_turn WHERE id = ?)
                ORDER BY started_at ASC
                """.formatted(TURN_COLUMNS))
                .param(workspaceId)
                .param(anchorTurnId)
                .query(ChangeLogDao::mapTurn)
                .list();
    }

    public void updateTurnStatus(String turnId, ChangeTurnStatus status, String barrierReason) {
        jdbc.sql("UPDATE ai_turn SET status = ?, barrier_reason = ? WHERE id = ?")
                .param(status.dbValue())
                .param(barrierReason)
                .param(turnId)
                .update();
    }

    public void acknowledgeUpTo(String workspaceId, String turnId) {
        jdbc.sql("""
                UPDATE ai_turn SET acknowledged = 1
                WHERE workspace_id = ?
                  AND started_at <= (SELECT started_at FROM ai_turn WHERE id = ?)
                """)
                .param(workspaceId)
                .param(turnId)
                .update();
    }

    public void insertChange(ChangeRow change) {
        jdbc.sql("""
                INSERT INTO ai_change (turn_id, seq, tool, file_path, summary_json, status)
                VALUES (?, ?, ?, ?, ?, ?)
                """)
                .param(change.turnId())
                .param(change.seq())
                .param(change.tool())
                .param(change.filePath())
                .param(change.summaryJson())
                .param(change.status())
                .update();
    }

    public void updateChangeStatus(String turnId, int seq, String status) {
        jdbc.sql("UPDATE ai_change SET status = ? WHERE turn_id = ? AND seq = ?")
                .param(status)
                .param(turnId)
                .param(seq)
                .update();
    }

    public void updateChangeStatusForFile(String turnId, String filePath, String status) {
        jdbc.sql("UPDATE ai_change SET status = ? WHERE turn_id = ? AND file_path = ?")
                .param(status)
                .param(turnId)
                .param(filePath)
                .update();
    }

    public List<ChangeRow> listChanges(String turnId) {
        return jdbc.sql("""
                SELECT turn_id, seq, tool, file_path, summary_json, status
                FROM ai_change
                WHERE turn_id = ?
                ORDER BY seq ASC
                """)
                .param(turnId)
                .query(ChangeLogDao::mapChange)
                .list();
    }

    public void insertSnapshot(SnapshotRow snapshot) {
        jdbc.sql("""
                INSERT INTO ai_snapshot (turn_id, file_path, kind, domain, payload_json)
                VALUES (?, ?, ?, ?, ?)
                ON CONFLICT(turn_id, file_path, kind, domain) DO NOTHING
                """)
                .param(snapshot.turnId())
                .param(snapshot.filePath())
                .param(snapshot.kind())
                .param(snapshot.domain())
                .param(snapshot.payloadJson())
                .update();
    }

    public Optional<String> loadSnapshotJson(String turnId, String filePath, String kind, String domain) {
        return jdbc.sql("""
                SELECT payload_json FROM ai_snapshot
                WHERE turn_id = ? AND file_path = ? AND kind = ? AND domain = ?
                """)
                .param(turnId)
                .param(filePath)
                .param(kind)
                .param(domain)
                .query(String.class)
                .optional();
    }

    public List<SnapshotRow> listSnapshots(String turnId, String kind) {
        return jdbc.sql("""
                SELECT turn_id, file_path, kind, domain, payload_json
                FROM ai_snapshot
                WHERE turn_id = ? AND kind = ?
                """)
                .param(turnId)
                .param(kind)
                .query(ChangeLogDao::mapSnapshot)
                .list();
    }

    public boolean hasBeforeSnapshots(String turnId) {
        Integer count = jdbc.sql("SELECT COUNT(*) FROM ai_snapshot WHERE turn_id = ? AND kind = ?")
                .param(turnId)
                .param(KIND_BEFORE)
                .query(Integer.class)
                .single();
        return count > 0;
    }

    public List<SnapshotRow> loadDiffMarkers(String workspaceId) {
        return jdbc.sql("""
                SELECT s.turn_id, s.file_path, s.kind, s.domain, s.payload_json
                FROM ai_snapshot s
                JOIN ai_turn t ON t.id = s.turn_id
                WHERE t.workspace_id = ?
                  AND t.acknowledged = 0
                  AND t.status != ?
                  AND s.kind = ?
                ORDER BY t.started_at ASC
                """)
                .param(workspaceId)
                .param(ChangeTurnStatus.REVERTED.dbValue())
                .param(KIND_DIFF)
                .query(ChangeLogDao::mapSnapshot)
                .list();
    }

    public void pruneSnapshots(String workspaceId, int keepTurns) {
        jdbc.sql("""
                DELETE FROM ai_snapshot
                WHERE kind IN (?, ?)
                  AND turn_id IN (
                    SELECT id FROM ai_turn
                    WHERE workspace_id = ?
                      AND id NOT IN (
                        SELECT id FROM ai_turn
                        WHERE workspace_id = ?
                        ORDER BY started_at DESC
                        LIMIT ?
                      )
                  )
                """)
                .param(KIND_BEFORE)
                .param(KIND_AFTER)
                .param(workspaceId)
                .param(workspaceId)
                .param(keepTurns)
                .update();
    }

    @Transactional
    public void deleteWorkspace(String workspaceId) {
        jdbc.sql("DELETE FROM ai_snapshot WHERE turn_id IN (SELECT id FROM ai_turn WHERE workspace_id = ?)")
                .param(workspaceId)
                .update();
        jdbc.sql("DELETE FROM ai_change WHERE turn_id IN (SELECT id FROM ai_turn WHERE workspace_id = ?)")
                .param(workspaceId)
                .update();
        jdbc.sql("DELETE FROM ai_turn WHERE workspace_id = ?")
                .param(workspaceId)
                .update();
    }

    private static TurnRow mapTurn(ResultSet rs, int rowNum) throws SQLException {
        return new TurnRow(
                rs.getString("id"),
                rs.getString("workspace_id"),
                rs.getString("prompt_snippet"),
                rs.getLong("started_at"),
                ChangeTurnStatus.fromDbValue(rs.getString("status")),
                rs.getInt("acknowledged") != 0,
                rs.getString("barrier_reason"));
    }

    private static ChangeRow mapChange(ResultSet rs, int rowNum) throws SQLException {
        return new ChangeRow(
                rs.getString("turn_id"),
                rs.getInt("seq"),
                rs.getString("tool"),
                rs.getString("file_path"),
                rs.getString("summary_json"),
                rs.getString("status"));
    }

    private static SnapshotRow mapSnapshot(ResultSet rs, int rowNum) throws SQLException {
        return new SnapshotRow(
                rs.getString("turn_id"),
                rs.getString("file_path"),
                rs.getString("kind"),
                rs.getString("domain"),
                rs.getString("payload_json"));
    }
}
