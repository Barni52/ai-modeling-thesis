package com.barnabas.aimodeling.platform.mcp;

import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicReference;

@Component
public class McpUserBinding {

    public record Binding(String userId, String workspaceId) {
    }

    private final AtomicReference<Binding> current = new AtomicReference<>();

    public void set(String userId, String workspaceId) {
        if (userId == null || userId.isBlank() || workspaceId == null || workspaceId.isBlank()) {
            return;
        }
        current.set(new Binding(userId.trim(), workspaceId.trim()));
    }

    public Binding get() {
        return current.get();
    }
}
