package com.barnabas.aimodeling.chat.persistence.sqlite;

import com.barnabas.aimodeling.chat.persistence.ChatPdfStore;
import com.barnabas.aimodeling.chat.persistence.PdfAttachmentMeta;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.util.List;
import java.util.Optional;

class SqliteChatPdfStore implements ChatPdfStore {

    private final JdbcClient jdbc;

    SqliteChatPdfStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void save(String workspaceId, int userMsgOrdinal,
                     String filename, String contentType, byte[] data) {
        jdbc.sql("""
                INSERT INTO pdf_attachment
                  (workspace_id, user_msg_ordinal, filename, content_type, size_bytes, data, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """)
                .param(workspaceId)
                .param(userMsgOrdinal)
                .param(filename)
                .param(contentType == null ? "application/octet-stream" : contentType)
                .param((long) data.length)
                .param(data)
                .param(System.currentTimeMillis())
                .update();
    }

    @Override
    public List<PdfAttachmentMeta> listMetaByWorkspace(String workspaceId) {
        return jdbc.sql("""
                SELECT id, workspace_id, user_msg_ordinal, filename, content_type, size_bytes, created_at
                FROM pdf_attachment
                WHERE workspace_id = ?
                ORDER BY id ASC
                """)
                .param(workspaceId)
                .query((rs, rowNum) -> new PdfAttachmentMeta(
                        rs.getLong("id"),
                        rs.getString("workspace_id"),
                        rs.getInt("user_msg_ordinal"),
                        rs.getString("filename"),
                        rs.getString("content_type"),
                        rs.getLong("size_bytes"),
                        rs.getLong("created_at")))
                .list();
    }

    @Override
    public Optional<byte[]> loadBytes(String workspaceId, String filename) {
        return jdbc.sql("""
                SELECT data FROM pdf_attachment
                WHERE workspace_id = ? AND filename = ?
                ORDER BY id DESC
                LIMIT 1
                """)
                .param(workspaceId)
                .param(filename)
                .query((rs, rowNum) -> rs.getBytes("data"))
                .optional();
    }

    @Override
    public void deleteByWorkspace(String workspaceId) {
        jdbc.sql("DELETE FROM pdf_attachment WHERE workspace_id = ?")
                .param(workspaceId)
                .update();
    }
}
