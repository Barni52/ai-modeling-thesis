package com.barnabas.aimodeling.platform.llm.prompt;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class PromptHolder {

    private static PromptLoader instance;

    public static String get(PromptKey key) {
        if (instance == null) throw new IllegalStateException("PromptHolder not initialized");
        return instance.get(key);
    }

    @EventListener(ApplicationReadyEvent.class)
    public void init(ApplicationReadyEvent event) {
        PromptHolder.instance = event.getApplicationContext()
                .getBean(PromptLoader.class);
    }
}
