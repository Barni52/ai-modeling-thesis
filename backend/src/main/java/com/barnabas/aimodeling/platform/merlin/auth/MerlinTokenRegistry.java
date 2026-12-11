package com.barnabas.aimodeling.platform.merlin.auth;

import org.springframework.stereotype.Component;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Component
public class MerlinTokenRegistry {

    private final ConcurrentMap<String, String> tokensByWorkspace = new ConcurrentHashMap<>();

    public void put(String workspaceId, String token) {
        if (workspaceId == null || token == null) {
            return;
        }
        tokensByWorkspace.put(workspaceId, token);
    }

    public String get(String workspaceId) {
        if (workspaceId == null) {
            return null;
        }
        return tokensByWorkspace.get(workspaceId);
    }
}
