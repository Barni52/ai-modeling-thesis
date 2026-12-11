package com.barnabas.aimodeling.chat.persistence.sqlite;

import com.barnabas.aimodeling.chat.memory.ChatMemorySanitizer;
import com.barnabas.aimodeling.chat.persistence.ChatPdfStore;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.ChatMessageDeserializer;
import dev.langchain4j.data.message.ChatMessageSerializer;
import dev.langchain4j.store.memory.chat.ChatMemoryStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

class SqliteChatMemoryStore implements ChatMemoryStore {

    private static final Logger log = LoggerFactory.getLogger(SqliteChatMemoryStore.class);
    private static final String UPSERT_SQL = """
            INSERT INTO chat_memory (workspace_id, messages_json, updated_at)
            VALUES (?, ?, ?)
            ON CONFLICT(workspace_id) DO UPDATE SET
              messages_json = excluded.messages_json,
              updated_at = excluded.updated_at
            """;

    private final JdbcClient jdbc;
    private final ChatPdfStore chatPdfStore;
    private final ConcurrentMap<String, List<ChatMessage>> cache = new ConcurrentHashMap<>();

    SqliteChatMemoryStore(JdbcClient jdbc, ChatPdfStore chatPdfStore) {
        this.jdbc = jdbc;
        this.chatPdfStore = chatPdfStore;
    }

    @Override
    public List<ChatMessage> getMessages(Object memoryId) {
        String workspaceId = memoryId.toString();
        List<ChatMessage> cached = cache.computeIfAbsent(workspaceId, this::loadFromDb);
        List<ChatMessage> sanitized = ChatMemorySanitizer.sanitize(cached);
        List<ChatMessage> pruned = ChatMemorySanitizer.pruneStaleToolRounds(sanitized);
        boolean repaired = ChatMemorySanitizer.changed(cached, sanitized);
        boolean shrunk = ChatMemorySanitizer.changed(sanitized, pruned);
        if (repaired || shrunk) {
            if (repaired) {
                log.warn("Chat memory for workspaceId={} repaired on read ({} -> {} messages)",
                        workspaceId, cached.size(), sanitized.size());
            }
            List<ChatMessage> snapshot = new ArrayList<>(pruned);
            cache.put(workspaceId, snapshot);
            persistRaw(workspaceId, snapshot);
        }
        return new ArrayList<>(pruned);
    }

    private List<ChatMessage> loadFromDb(String workspaceId) {
        Optional<String> json = jdbc.sql("SELECT messages_json FROM chat_memory WHERE workspace_id = ?")
                .param(workspaceId)
                .query(String.class)
                .optional();
        if (json.isEmpty() || json.get().isBlank()) {
            return new ArrayList<>();
        }
        try {
            return new ArrayList<>(ChatMessageDeserializer.messagesFromJson(json.get()));
        } catch (Exception e) {
            log.error("Failed to deserialize chat memory for workspaceId={}: {}", workspaceId, e.toString());
            return new ArrayList<>();
        }
    }

    @Override
    public void updateMessages(Object memoryId, List<ChatMessage> messages) {
        String workspaceId = memoryId.toString();
        List<ChatMessage> sanitized = ChatMemorySanitizer.sanitize(messages);
        if (ChatMemorySanitizer.changed(messages, sanitized)) {
            log.warn("Chat memory for workspaceId={} repaired on write ({} -> {} messages)",
                    workspaceId, messages.size(), sanitized.size());
        }
        List<ChatMessage> pruned = ChatMemorySanitizer.pruneStaleToolRounds(sanitized);
        cache.put(workspaceId, new ArrayList<>(pruned));
        persistRaw(workspaceId, pruned);
    }

    private void persistRaw(String workspaceId, List<ChatMessage> messages) {
        String json = ChatMessageSerializer.messagesToJson(messages);
        try {
            jdbc.sql(UPSERT_SQL)
                    .param(workspaceId)
                    .param(json)
                    .param(System.currentTimeMillis())
                    .update();
        } catch (RuntimeException e) {
            log.warn("Failed to persist chat memory for workspaceId={}: {}", workspaceId, e.toString());
        }
    }

    @Override
    @Transactional
    public void deleteMessages(Object memoryId) {
        String workspaceId = memoryId.toString();
        cache.remove(workspaceId);
        jdbc.sql("DELETE FROM chat_memory WHERE workspace_id = ?")
                .param(workspaceId)
                .update();
        chatPdfStore.deleteByWorkspace(workspaceId);
    }
}
