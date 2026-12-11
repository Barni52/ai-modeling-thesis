package com.barnabas.aimodeling.platform.mcp;

import com.barnabas.aimodeling.platform.llm.prompt.PromptKey;
import com.barnabas.aimodeling.platform.llm.prompt.PromptLoader;
import io.modelcontextprotocol.common.McpTransportContext;
import io.modelcontextprotocol.server.McpServer;
import io.modelcontextprotocol.server.McpStatelessSyncServer;
import io.modelcontextprotocol.server.transport.HttpServletStatelessServerTransport;
import io.modelcontextprotocol.spec.McpSchema;
import org.springframework.boot.web.servlet.ServletRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Map;

@Configuration
public class McpServerConfig {

    static final String USER_ID_KEY = "user";

    @Bean
    public HttpServletStatelessServerTransport mcpTransport() {
        return HttpServletStatelessServerTransport.builder()
                .contextExtractor(request -> {
                    String userId = request.getParameter(USER_ID_KEY);
                    return userId == null
                            ? McpTransportContext.EMPTY
                            : McpTransportContext.create(Map.of(USER_ID_KEY, userId));
                })
                .build();
    }

    @Bean
    public McpStatelessSyncServer mcpServer(HttpServletStatelessServerTransport transport,
                                            McpToolBridge toolBridge,
                                            PromptLoader promptLoader) {
        return McpServer.sync(transport)
                .serverInfo("ai-modeling", "0.0.1")
                .capabilities(McpSchema.ServerCapabilities.builder().tools(false).build())
                .instructions(promptLoader.get(PromptKey.MCP_PREAMBLE))
                .tools(toolBridge.buildToolSpecifications())
                .build();
    }

    @Bean
    public ServletRegistrationBean<HttpServletStatelessServerTransport> mcpServletRegistration(
            HttpServletStatelessServerTransport transport) {
        return new ServletRegistrationBean<>(transport, "/mcp");
    }
}
