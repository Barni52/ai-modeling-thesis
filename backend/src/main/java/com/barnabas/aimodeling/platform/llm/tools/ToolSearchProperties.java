package com.barnabas.aimodeling.platform.llm.tools;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "tools.semantic-search")
public record ToolSearchProperties(
        boolean enabled,
        int maxResults
) {
    public ToolSearchProperties {
        if (maxResults <= 0) maxResults = 6;
    }
}
