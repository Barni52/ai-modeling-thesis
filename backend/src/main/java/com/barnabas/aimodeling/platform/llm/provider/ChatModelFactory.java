package com.barnabas.aimodeling.platform.llm.provider;

import dev.langchain4j.model.anthropic.AnthropicChatModel;
import dev.langchain4j.model.anthropic.AnthropicStreamingChatModel;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.model.googleai.GoogleAiGeminiChatModel;
import dev.langchain4j.model.googleai.GoogleAiGeminiStreamingChatModel;
import dev.langchain4j.model.mistralai.MistralAiChatModel;
import dev.langchain4j.model.mistralai.MistralAiStreamingChatModel;
import dev.langchain4j.model.ollama.OllamaChatModel;
import dev.langchain4j.model.ollama.OllamaStreamingChatModel;
import dev.langchain4j.model.openai.OpenAiChatModel;
import dev.langchain4j.model.openai.OpenAiChatRequestParameters;
import dev.langchain4j.model.openai.OpenAiStreamingChatModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Map;

@Component
public class ChatModelFactory {

    private final String geminiApiKey;
    private final String openaiApiKey;
    private final String anthropicApiKey;
    private final String ollamaBaseUrl;
    private final String deepseekApiKey;
    private final String deepseekBaseUrl;
    private final boolean deepseekThinkingEnabled;
    private final String mistralApiKey;
    private final Provider defaultProvider;
    private final String defaultModel;
    private final ProviderAvailability providerAvailability;

    public ChatModelFactory(
            @Value("${llm.gemini.api-key:}") String geminiApiKey,
            @Value("${llm.openai.api-key:}") String openaiApiKey,
            @Value("${llm.anthropic.api-key:}") String anthropicApiKey,
            @Value("${llm.ollama.base-url:http://localhost:11434}") String ollamaBaseUrl,
            @Value("${llm.deepseek.api-key:}") String deepseekApiKey,
            @Value("${llm.deepseek.base-url:https://api.deepseek.com/v1}") String deepseekBaseUrl,
            @Value("${llm.deepseek.thinking.enabled:true}") boolean deepseekThinkingEnabled,
            @Value("${llm.mistral.api-key:}") String mistralApiKey,
            @Value("${llm.default.provider:GEMINI}") String defaultProvider,
            @Value("${llm.default.model:gemini-2.5-flash}") String defaultModel,
            ProviderAvailability providerAvailability) {
        this.geminiApiKey = geminiApiKey;
        this.openaiApiKey = openaiApiKey;
        this.anthropicApiKey = anthropicApiKey;
        this.ollamaBaseUrl = ollamaBaseUrl;
        this.deepseekApiKey = deepseekApiKey;
        this.deepseekBaseUrl = deepseekBaseUrl;
        this.deepseekThinkingEnabled = deepseekThinkingEnabled;
        this.mistralApiKey = mistralApiKey;
        this.defaultProvider = Provider.valueOf(defaultProvider.toUpperCase());
        this.defaultModel = defaultModel;
        this.providerAvailability = providerAvailability;
    }

    public ModelSelection resolve(ModelSelection requested) {
        Provider provider = (requested != null && requested.provider() != null)
                ? requested.provider()
                : defaultProvider;
        String modelName = (requested != null && requested.modelName() != null && !requested.modelName().isBlank())
                ? requested.modelName()
                : (provider == defaultProvider ? defaultModel : defaultModelFor(provider));
        return new ModelSelection(provider, modelName);
    }

    private String defaultModelFor(Provider provider) {
        return switch (provider) {
            case GEMINI -> "gemini-3-flash-preview";
            case OPENAI -> "gpt-5.4-mini";
            case ANTHROPIC -> "claude-haiku-4-5";
            case OLLAMA -> "qwen3:14b";
            case DEEPSEEK -> "deepseek-v4-flash";
            case MISTRAL -> "mistral-small-latest";
        };
    }

    public ChatModel build(ModelSelection selection) {
        ModelSelection resolved = resolve(selection);
        providerAvailability.requireEnabled(resolved.provider());
        Duration timeout = Duration.ofDays(1);
        return switch (resolved.provider()) {
            case GEMINI -> {
                if (geminiApiKey == null || geminiApiKey.isBlank()) {
                    throw new MissingApiKeyException(Provider.GEMINI, "llm.gemini.api-key");
                }
                yield GoogleAiGeminiChatModel.builder()
                        .apiKey(geminiApiKey)
                        .modelName(resolved.modelName())
                        .timeout(timeout)
                        .maxRetries(2)
                        .logRequestsAndResponses(true)
                        .build();
            }
            case OPENAI -> {
                if (openaiApiKey == null || openaiApiKey.isBlank()) {
                    throw new MissingApiKeyException(Provider.OPENAI, "llm.openai.api-key");
                }
                yield OpenAiChatModel.builder()
                        .apiKey(openaiApiKey)
                        .modelName(resolved.modelName())
                        .timeout(timeout)
                        .maxRetries(2)
                        .logRequests(true)
                        .logResponses(true)
                        .build();
            }
            case ANTHROPIC -> {
                if (anthropicApiKey == null || anthropicApiKey.isBlank()) {
                    throw new MissingApiKeyException(Provider.ANTHROPIC, "llm.anthropic.api-key");
                }
                yield AnthropicChatModel.builder()
                        .apiKey(anthropicApiKey)
                        .modelName(resolved.modelName())
                        .timeout(timeout)
                        .maxRetries(2)
                        .cacheSystemMessages(true)
                        .cacheTools(true)
                        .logRequests(true)
                        .logResponses(true)
                        .build();
            }
            case OLLAMA -> OllamaChatModel.builder()
                    .baseUrl(ollamaBaseUrl)
                    .modelName(resolved.modelName())
                    .timeout(timeout)
                    .logRequests(true)
                    .logResponses(true)
                    .build();
            case DEEPSEEK -> {
                if (deepseekApiKey == null || deepseekApiKey.isBlank()) {
                    throw new MissingApiKeyException(Provider.DEEPSEEK, "llm.deepseek.api-key");
                }
                yield OpenAiChatModel.builder()
                        .baseUrl(deepseekBaseUrl)
                        .apiKey(deepseekApiKey)
                        .modelName(resolved.modelName())
                        .timeout(timeout)
                        .maxRetries(2)
                        .defaultRequestParameters(deepseekThinkingParams())
                        .returnThinking(deepseekThinkingEnabled)
                        .sendThinking(deepseekThinkingEnabled)
                        .logRequests(true)
                        .logResponses(true)
                        .build();
            }
            case MISTRAL -> {
                if (mistralApiKey == null || mistralApiKey.isBlank()) {
                    throw new MissingApiKeyException(Provider.MISTRAL, "llm.mistral.api-key");
                }
                yield MistralAiChatModel.builder()
                        .apiKey(mistralApiKey)
                        .modelName(resolved.modelName())
                        .timeout(timeout)
                        .maxRetries(2)
                        .logRequests(true)
                        .logResponses(true)
                        .build();
            }
        };
    }

    private OpenAiChatRequestParameters deepseekThinkingParams() {
        String type = deepseekThinkingEnabled ? "enabled" : "disabled";
        return OpenAiChatRequestParameters.builder()
                .customParameters(Map.of("thinking", Map.of("type", type)))
                .build();
    }

    public StreamingChatModel buildStreaming(ModelSelection selection) {
        ModelSelection resolved = resolve(selection);
        providerAvailability.requireEnabled(resolved.provider());
        Duration timeout = Duration.ofDays(1);
        return switch (resolved.provider()) {
            case GEMINI -> {
                if (geminiApiKey == null || geminiApiKey.isBlank()) {
                    throw new MissingApiKeyException(Provider.GEMINI, "llm.gemini.api-key");
                }
                yield GoogleAiGeminiStreamingChatModel.builder()
                        .apiKey(geminiApiKey)
                        .modelName(resolved.modelName())
                        .timeout(timeout)
                        .logRequestsAndResponses(true)
                        .build();
            }
            case OPENAI -> {
                if (openaiApiKey == null || openaiApiKey.isBlank()) {
                    throw new MissingApiKeyException(Provider.OPENAI, "llm.openai.api-key");
                }
                yield OpenAiStreamingChatModel.builder()
                        .apiKey(openaiApiKey)
                        .modelName(resolved.modelName())
                        .timeout(timeout)
                        .logRequests(true)
                        .logResponses(true)
                        .build();
            }
            case ANTHROPIC -> {
                if (anthropicApiKey == null || anthropicApiKey.isBlank()) {
                    throw new MissingApiKeyException(Provider.ANTHROPIC, "llm.anthropic.api-key");
                }
                yield AnthropicStreamingChatModel.builder()
                        .apiKey(anthropicApiKey)
                        .modelName(resolved.modelName())
                        .timeout(timeout)
                        .cacheSystemMessages(true)
                        .cacheTools(true)
                        .logRequests(true)
                        .logResponses(true)
                        .build();
            }
            case OLLAMA -> OllamaStreamingChatModel.builder()
                    .baseUrl(ollamaBaseUrl)
                    .modelName(resolved.modelName())
                    .timeout(timeout)
                    .logRequests(true)
                    .logResponses(true)
                    .build();
            case DEEPSEEK -> {
                if (deepseekApiKey == null || deepseekApiKey.isBlank()) {
                    throw new MissingApiKeyException(Provider.DEEPSEEK, "llm.deepseek.api-key");
                }
                yield OpenAiStreamingChatModel.builder()
                        .baseUrl(deepseekBaseUrl)
                        .apiKey(deepseekApiKey)
                        .modelName(resolved.modelName())
                        .timeout(timeout)
                        .defaultRequestParameters(deepseekThinkingParams())
                        .returnThinking(deepseekThinkingEnabled)
                        .sendThinking(deepseekThinkingEnabled)
                        .logRequests(true)
                        .logResponses(true)
                        .build();
            }
            case MISTRAL -> {
                if (mistralApiKey == null || mistralApiKey.isBlank()) {
                    throw new MissingApiKeyException(Provider.MISTRAL, "llm.mistral.api-key");
                }
                yield MistralAiStreamingChatModel.builder()
                        .apiKey(mistralApiKey)
                        .modelName(resolved.modelName())
                        .timeout(timeout)
                        .logRequests(true)
                        .logResponses(true)
                        .build();
            }
        };
    }

    public boolean supportsStreaming(ModelSelection selection) {
        return true;
    }
}
