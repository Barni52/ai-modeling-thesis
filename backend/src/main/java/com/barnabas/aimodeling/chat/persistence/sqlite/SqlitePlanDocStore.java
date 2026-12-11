package com.barnabas.aimodeling.chat.persistence.sqlite;

import com.barnabas.aimodeling.chat.persistence.PlanDocStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.util.Optional;

class SqlitePlanDocStore implements PlanDocStore {

    private static final Logger log = LoggerFactory.getLogger(SqlitePlanDocStore.class);
    private static final String UPSERT_SQL = """
            INSERT INTO plan_doc (workspace_id, content, updated_at)
            VALUES (?, ?, ?)
            ON CONFLICT(workspace_id) DO UPDATE SET
              content = excluded.content,
              updated_at = excluded.updated_at
            """;

    private final JdbcClient jdbc;

    SqlitePlanDocStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public String getPlan(String workspaceId) {
        try {
            Optional<String> content = jdbc.sql("SELECT content FROM plan_doc WHERE workspace_id = ?")
                    .param(workspaceId)
                    .query(String.class)
                    .optional();
            return content.orElse("");
        } catch (RuntimeException e) {
            log.warn("Failed to read plan doc for workspaceId={}: {}", workspaceId, e.toString());
            return "";
        }
    }

    @Override
    public void savePlan(String workspaceId, String content) {
        try {
            jdbc.sql(UPSERT_SQL)
                    .param(workspaceId)
                    .param(content == null ? "" : content)
                    .param(System.currentTimeMillis())
                    .update();
        } catch (RuntimeException e) {
            log.warn("Failed to save plan doc for workspaceId={}: {}", workspaceId, e.toString());
        }
    }

    @Override
    public void clearPlan(String workspaceId) {
        try {
            jdbc.sql("DELETE FROM plan_doc WHERE workspace_id = ?")
                    .param(workspaceId)
                    .update();
        } catch (RuntimeException e) {
            log.warn("Failed to clear plan doc for workspaceId={}: {}", workspaceId, e.toString());
        }
    }
}
