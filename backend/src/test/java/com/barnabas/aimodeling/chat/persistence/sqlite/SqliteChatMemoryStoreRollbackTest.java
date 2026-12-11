package com.barnabas.aimodeling.chat.persistence.sqlite;

import com.barnabas.aimodeling.chat.persistence.ChatPdfStore;
import com.barnabas.aimodeling.chat.persistence.PdfAttachmentMeta;
import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class SqliteChatMemoryStoreRollbackTest {

    private SingleConnectionDataSource dataSource;
    private SqliteChatMemoryStore store;

    @BeforeEach
    void setUp() {
        dataSource = new SingleConnectionDataSource("jdbc:sqlite::memory:", true);
        dataSource.setDriverClassName("org.sqlite.JDBC");
        JdbcClient jdbc = JdbcClient.create(dataSource);
        jdbc.sql("""
                CREATE TABLE IF NOT EXISTS chat_memory (
                  workspace_id   TEXT PRIMARY KEY,
                  messages_json  TEXT NOT NULL,
                  updated_at     INTEGER NOT NULL
                )
                """).update();
        store = new SqliteChatMemoryStore(jdbc, new NoopChatPdfStore());
    }

    @AfterEach
    void tearDown() {
        dataSource.destroy();
    }

    @Test
    void restoringSnapshotWipesTheCancelledTurn() {
        String workspaceId = "ws-1";
        store.updateMessages(workspaceId, List.of(
                SystemMessage.from("You are a modeling assistant."),
                UserMessage.from("hi"),
                AiMessage.from("hello")));

        List<ChatMessage> snapshot = store.getMessages(workspaceId);
        assertThat(snapshot).hasSize(3);

        List<ChatMessage> midTurn = new ArrayList<>(snapshot);
        midTurn.add(UserMessage.from("do X"));
        midTurn.add(AiMessage.builder()
                .toolExecutionRequests(List.of(ToolExecutionRequest.builder()
                        .id("call-1")
                        .name("createProduct")
                        .arguments("{}")
                        .build()))
                .build());
        store.updateMessages(workspaceId, midTurn);
        assertThat(store.getMessages(workspaceId)).hasSize(5);

        store.updateMessages(workspaceId, snapshot);

        List<ChatMessage> restored = store.getMessages(workspaceId);
        assertThat(restored).hasSize(3);
        assertThat(restored).noneMatch(SqliteChatMemoryStoreRollbackTest::hasToolCalls);
        assertThat(userTexts(restored)).containsExactly("hi");
    }

    private static boolean hasToolCalls(ChatMessage message) {
        return message instanceof AiMessage ai
                && ai.toolExecutionRequests() != null
                && !ai.toolExecutionRequests().isEmpty();
    }

    private static List<String> userTexts(List<ChatMessage> messages) {
        return messages.stream()
                .filter(UserMessage.class::isInstance)
                .map(message -> ((UserMessage) message).singleText())
                .toList();
    }

    private static final class NoopChatPdfStore implements ChatPdfStore {
        @Override
        public void save(String workspaceId, int userMsgOrdinal, String filename, String contentType, byte[] data) {
        }

        @Override
        public List<PdfAttachmentMeta> listMetaByWorkspace(String workspaceId) {
            return List.of();
        }

        @Override
        public Optional<byte[]> loadBytes(String workspaceId, String filename) {
            return Optional.empty();
        }

        @Override
        public void deleteByWorkspace(String workspaceId) {
        }
    }
}
