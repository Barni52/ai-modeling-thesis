package com.barnabas.aimodeling.platform.llm.provider;

import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/llm")
@CrossOrigin(origins = "*", allowedHeaders = "*")
public class SupportedModelsController {

    private final ProviderAvailability providerAvailability;

    public SupportedModelsController(ProviderAvailability providerAvailability) {
        this.providerAvailability = providerAvailability;
    }

    private static final List<CatalogEntry> CATALOG = List.of(
        new CatalogEntry("GEMINI", "Google Gemini", List.of(
            new ModelEntry("gemini-3-flash-preview", "Gemini 3 Flash"),
            new ModelEntry("gemini-3.1-pro-preview", "Gemini 3.1 Pro")
        ), "full", true),
        new CatalogEntry("OPENAI", "OpenAI", List.of(
            new ModelEntry("gpt-5.4-mini", "GPT-5.4 Mini"),
            new ModelEntry("gpt-5.5", "GPT-5.5")
        ), "full", true),
        new CatalogEntry("ANTHROPIC", "Anthropic", List.of(
            new ModelEntry("claude-haiku-4-5", "Claude Haiku 4.5"),
            new ModelEntry("claude-opus-4-7", "Claude Opus 4.7")
        ), "full", true),
        new CatalogEntry("OLLAMA", "Ollama (local)", List.of(
            new ModelEntry("qwen3:14b", "Qwen 3 14B")
        ), "limited", true),
        new CatalogEntry("DEEPSEEK", "DeepSeek", List.of(
            new ModelEntry("deepseek-v4-flash", "DeepSeek V4 Flash"),
            new ModelEntry("deepseek-v4-pro", "DeepSeek V4 Pro")
        ), "full", true),
        new CatalogEntry("MISTRAL", "Mistral", List.of(
            new ModelEntry("mistral-small-latest", "Mistral Small 4"),
            new ModelEntry("mistral-medium-latest", "Mistral Medium 3.5")
        ), "full", true)
    );

    @GetMapping("/models")
    public List<Map<String, Object>> listModels() {
        List<Map<String, Object>> result = new ArrayList<>();
        for (CatalogEntry e : CATALOG) {
            List<Map<String, String>> models = new ArrayList<>();
            for (ModelEntry m : e.models) {
                models.add(Map.of("name", m.name, "displayName", m.displayName));
            }
            boolean enabled = providerAvailability.isEnabled(Provider.valueOf(e.provider));
            result.add(Map.of(
                "provider", e.provider,
                "providerDisplayName", e.providerDisplayName,
                "models", models,
                "toolCalling", e.toolCalling,
                "enabled", enabled,
                "streaming", e.streaming
            ));
        }
        return result;
    }

    @GetMapping("/active")
    public boolean llmActive(){
        return true;
    }

    private record CatalogEntry(
        String provider,
        String providerDisplayName,
        List<ModelEntry> models,
        String toolCalling,
        boolean streaming
    ) {
    }

    private record ModelEntry(String name, String displayName) {
    }
}
