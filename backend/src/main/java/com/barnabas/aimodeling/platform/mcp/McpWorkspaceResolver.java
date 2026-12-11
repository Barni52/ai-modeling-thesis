package com.barnabas.aimodeling.platform.mcp;

import io.modelcontextprotocol.common.McpTransportContext;
import org.springframework.stereotype.Component;

@Component
public class McpWorkspaceResolver {

    public record Resolution(String workspaceId, String boundWorkspaceId, String error) {

        public boolean failed() {
            return error != null;
        }

        static Resolution of(String workspaceId, String boundWorkspaceId) {
            return new Resolution(workspaceId, boundWorkspaceId, null);
        }

        static Resolution failure(String error) {
            return new Resolution(null, null, error);
        }
    }

    private final McpUserBinding userBinding;
    private final McpProperties mcpProperties;

    public McpWorkspaceResolver(McpUserBinding userBinding, McpProperties mcpProperties) {
        this.userBinding = userBinding;
        this.mcpProperties = mcpProperties;
    }

    public Resolution resolve(McpTransportContext transportContext, String requestedWorkspaceId) {
        String userId = (String) transportContext.get(McpServerConfig.USER_ID_KEY);
        if (userId == null || userId.isBlank()) {
            return Resolution.failure("Missing 'user' query parameter. Connect to "
                    + mcpProperties.getPublicBaseUrl() + "/mcp?user=<your-user-id> — copy the ready-made URL "
                    + "via the copy button in the AI panel of m.model.air.");
        }
        McpUserBinding.Binding binding = userBinding.get();
        if (binding == null) {
            return Resolution.failure("No workspace is bound yet — open your workspace in m.model.air "
                    + "so it syncs to this server, then retry.");
        }
        if (!binding.userId().equals(userId.trim())) {
            return Resolution.failure("This server is currently bound to a different account. Focus your "
                    + "workspace in m.model.air to claim it; if you switched Merlin accounts, copy the new "
                    + "MCP URL from the AI panel and reconnect with it.");
        }
        if (requestedWorkspaceId != null && !requestedWorkspaceId.isBlank()) {
            return Resolution.of(requestedWorkspaceId.trim(), binding.workspaceId());
        }
        return Resolution.of(binding.workspaceId(), binding.workspaceId());
    }
}
