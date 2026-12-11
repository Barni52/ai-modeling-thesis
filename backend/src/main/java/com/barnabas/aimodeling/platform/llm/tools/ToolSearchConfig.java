package com.barnabas.aimodeling.platform.llm.tools;

import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.embedding.onnx.allminilml6v2q.AllMiniLmL6V2QuantizedEmbeddingModel;
import dev.langchain4j.service.tool.search.ToolSearchStrategy;
import dev.langchain4j.service.tool.search.vector.VectorToolSearchStrategy;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnProperty(name = "tools.semantic-search.enabled", havingValue = "true")
@EnableConfigurationProperties(ToolSearchProperties.class)
public class ToolSearchConfig {

    @Bean
    public EmbeddingModel toolEmbeddingModel() {
        return new AllMiniLmL6V2QuantizedEmbeddingModel();
    }

    @Bean
    public ToolSearchStrategy toolSearchStrategy(EmbeddingModel toolEmbeddingModel,
                                                 ToolSearchProperties properties) {
        return VectorToolSearchStrategy.builder()
                .embeddingModel(toolEmbeddingModel)
                .maxResults(properties.maxResults())
                .build();
    }
}
