package com.barnabas.aimodeling.platform.llm.provider;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.Map;

@Component
public class ProviderAvailability {

    private final Map<Provider, Boolean> enabled;

    public ProviderAvailability(
            @Value("${llm.gemini.enabled:true}") boolean gemini,
            @Value("${llm.openai.enabled:true}") boolean openai,
            @Value("${llm.anthropic.enabled:true}") boolean anthropic,
            @Value("${llm.ollama.enabled:true}") boolean ollama,
            @Value("${llm.deepseek.enabled:true}") boolean deepseek,
            @Value("${llm.mistral.enabled:true}") boolean mistral) {
        this.enabled = new EnumMap<>(Provider.class);
        this.enabled.put(Provider.GEMINI, gemini);
        this.enabled.put(Provider.OPENAI, openai);
        this.enabled.put(Provider.ANTHROPIC, anthropic);
        this.enabled.put(Provider.OLLAMA, ollama);
        this.enabled.put(Provider.DEEPSEEK, deepseek);
        this.enabled.put(Provider.MISTRAL, mistral);
    }

    public boolean isEnabled(Provider provider) {
        return enabled.getOrDefault(provider, false);
    }

    public void requireEnabled(Provider provider) {
        if (!isEnabled(provider)) {
            throw new ProviderDisabledException(provider, "llm." + provider.name().toLowerCase() + ".enabled");
        }
    }
}
