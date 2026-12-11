package com.barnabas.aimodeling.platform.llm.prompt;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.ResourcePatternResolver;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

@Component
public class PromptLoader {

    private static final Logger log = LoggerFactory.getLogger(PromptLoader.class);
    private static final String PROMPTS_ROOT = "prompts/";

    private final Map<String, String> prompts = new HashMap<>();
    private final ResourcePatternResolver resolver;

    public PromptLoader(ResourcePatternResolver resolver) throws IOException {
        this.resolver = resolver;
        loadAll();
    }

    private void loadAll() throws IOException {
        Resource[] resources = resolver.getResources(
                "classpath:" + PROMPTS_ROOT + "**/*.txt"
        );

        for (Resource resource : resources) {
            String key = deriveKey(resource);
            String content = resource.getContentAsString(StandardCharsets.UTF_8);
            prompts.put(key, content);
            log.debug("Loaded prompt: {}", key);
        }
        log.info("Loaded {} prompts", prompts.size());
    }

    private String deriveKey(Resource resource) throws IOException {
        String path = resource.getURL().getPath();
        int rootIdx = path.indexOf(PROMPTS_ROOT);
        String relative = path.substring(rootIdx + PROMPTS_ROOT.length());
        return relative.replaceAll("\\.txt$", "");
    }

    public String get(String key) {
        String prompt = prompts.get(key);
        if (prompt == null) {
            throw new IllegalArgumentException("No prompt found for key: " + key);
        }
        return prompt;
    }

    public String get(PromptKey promptKey) {
        return get(promptKey.key());
    }

    public Map<String, String> getAll() {
        return Collections.unmodifiableMap(prompts);
    }
}
