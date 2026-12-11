package com.barnabas.aimodeling.chat.persistence.sqlite;

import com.barnabas.aimodeling.chat.persistence.ChatPdfStore;
import com.barnabas.aimodeling.chat.persistence.PlanDocStore;
import dev.langchain4j.store.memory.chat.ChatMemoryStore;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;

@Configuration
@ConditionalOnProperty(name = "aimodeling.persistence.backend", havingValue = "sqlite", matchIfMissing = true)
public class SqlitePersistenceConfig {

    @Bean
    public ChatPdfStore chatPdfStore(JdbcClient jdbcClient) {
        return new SqliteChatPdfStore(jdbcClient);
    }

    @Bean
    public ChatMemoryStore chatMemoryStore(JdbcClient jdbcClient, ChatPdfStore chatPdfStore) {
        return new SqliteChatMemoryStore(jdbcClient, chatPdfStore);
    }

    @Bean
    public PlanDocStore planDocStore(JdbcClient jdbcClient) {
        return new SqlitePlanDocStore(jdbcClient);
    }
}
