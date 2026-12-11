package com.barnabas.aimodeling.platform.mcp;

import com.barnabas.aimodeling.feature.checker.WorkspaceCheckerTools;
import com.barnabas.aimodeling.feature.config.ConfigTools;
import com.barnabas.aimodeling.feature.localization.LocalizationTools;
import com.barnabas.aimodeling.feature.product.ProductStructureTools;
import com.barnabas.aimodeling.feature.regressiontest.RegressionTestTools;
import com.barnabas.aimodeling.feature.rule.RuleModelingTools;
import com.barnabas.aimodeling.feature.structuralrule.StructuralRuleTools;
import com.barnabas.aimodeling.feature.workspace.MerlinRemoteWorkspaceService;
import com.barnabas.aimodeling.feature.workspace.WorkspaceTools;
import com.barnabas.aimodeling.model.workspace.RemoteWorkspaceEntry;
import com.barnabas.aimodeling.platform.llm.prompt.PromptKey;
import com.barnabas.aimodeling.platform.llm.prompt.PromptLoader;
import com.barnabas.aimodeling.platform.llm.tools.ToolMethodScanner;
import com.barnabas.aimodeling.platform.merlin.auth.MerlinTokenRegistry;
import com.barnabas.aimodeling.platform.merlin.context.MerlinContext;
import com.barnabas.aimodeling.platform.merlin.context.MerlinContextFactory;
import com.barnabas.aimodeling.platform.merlin.context.MerlinContextHolder;
import com.barnabas.aimodeling.platform.sse.ProgressEvent;
import com.barnabas.aimodeling.platform.sse.ProgressPublisher;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.agent.tool.ToolSpecification;
import dev.langchain4j.internal.JsonSchemaElementUtils;
import dev.langchain4j.invocation.InvocationContext;
import dev.langchain4j.service.tool.DefaultToolExecutor;
import dev.langchain4j.service.tool.ToolExecutionResult;
import io.modelcontextprotocol.common.McpTransportContext;
import io.modelcontextprotocol.server.McpStatelessServerFeatures;
import io.modelcontextprotocol.spec.McpSchema;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import java.util.stream.Collectors;

@Component
public class McpToolBridge {

    private static final Logger log = LoggerFactory.getLogger(McpToolBridge.class);

    private static final String WORKSPACE_ID_ARGUMENT = "workspaceId";
    private static final String WORKSPACE_ID_ARGUMENT_DESCRIPTION =
            "Optional. Id of the workspace to operate on (see listWorkspaces). Omit to use the workspace the user "
                    + "last focused in m.model.air. When told to work in a specific workspace, pass it on EVERY call.";

    private static final String DOCTRINE_TOOL_NAME = "getModelingDoctrine";
    private static final String DOCTRINE_TOOL_DESCRIPTION =
            "Returns the complete Merlin modeling doctrine: the declarative rule execution model, activation & "
                    + "visibility rules, valid feature shapes, rule-expression patterns, computed/derived values, "
                    + "quantity variables, knowledge modules, and the validation workflow. MUST be called once at the "
                    + "start of a session, before the first create or edit tool call; follow it exactly.";

    private static final String REFRESH_TOOL_NAME = "refreshWorkspace";
    private static final String REFRESH_TOOL_DESCRIPTION =
            "Tells the user's open m.model.air UI to reload the workspace file tree so it shows the changes you made. "
                    + "It changes nothing in the model itself. Call it once after finishing a batch of modeling " +
                            "changes "
                    + "(not after every single edit).";
    private static final String REFRESH_EVENT_TYPE = "workspace.refresh";

    private static final String ACTIVE_WORKSPACE_TOOL_NAME = "getActiveWorkspace";
    private static final String ACTIVE_WORKSPACE_TOOL_DESCRIPTION =
            "Returns the id of the workspace tool calls operate on: the given workspaceId, or otherwise the "
                    + "workspace the user last focused in m.model.air. Call it once at the start of a session to "
                    + "confirm the target before the first create or edit tool call.";

    private static final String LIST_WORKSPACES_TOOL_NAME = "listWorkspaces";
    private static final String LIST_WORKSPACES_TOOL_DESCRIPTION =
            "Lists the workspaces available to the user's account: id, name and type. Modeling happens in PERSONAL "
                    + "workspaces; SHARED ones are the upstream they sync to. Use it to find the id to pass as "
                    + "workspaceId when you must work in a specific workspace.";

    private final ToolMethodScanner toolMethodScanner;
    private final List<Object> toolBeans;
    private final MerlinContextFactory merlinContextFactory;
    private final MerlinTokenRegistry tokenRegistry;
    private final McpWorkspaceResolver workspaceResolver;
    private final MerlinRemoteWorkspaceService remoteWorkspaceService;
    private final PromptLoader promptLoader;
    private final ProgressPublisher progressPublisher;
    private final ObjectMapper objectMapper;
    private final Map<String, MerlinContext> contexts = new ConcurrentHashMap<>();

    public McpToolBridge(ToolMethodScanner toolMethodScanner,
                         ProductStructureTools productStructureTools,
                         RuleModelingTools ruleModelingTools,
                         StructuralRuleTools structuralRuleTools,
                         WorkspaceCheckerTools workspaceCheckerTools,
                         RegressionTestTools regressionTestTools,
                         LocalizationTools localizationTools,
                         ConfigTools configTools,
                         WorkspaceTools workspaceTools,
                         MerlinContextFactory merlinContextFactory,
                         MerlinTokenRegistry tokenRegistry,
                         McpWorkspaceResolver workspaceResolver,
                         MerlinRemoteWorkspaceService remoteWorkspaceService,
                         PromptLoader promptLoader,
                         ProgressPublisher progressPublisher,
                         ObjectMapper objectMapper) {
        this.toolMethodScanner = toolMethodScanner;
        this.toolBeans = List.of(productStructureTools, ruleModelingTools, structuralRuleTools,
                workspaceCheckerTools, regressionTestTools, localizationTools, configTools, workspaceTools);
        this.merlinContextFactory = merlinContextFactory;
        this.tokenRegistry = tokenRegistry;
        this.workspaceResolver = workspaceResolver;
        this.remoteWorkspaceService = remoteWorkspaceService;
        this.promptLoader = promptLoader;
        this.progressPublisher = progressPublisher;
        this.objectMapper = objectMapper;
    }

    public List<McpStatelessServerFeatures.SyncToolSpecification> buildToolSpecifications() {
        List<McpStatelessServerFeatures.SyncToolSpecification> specifications = new ArrayList<>();
        specifications.add(doctrineToolSpecification());
        specifications.add(refreshToolSpecification());
        specifications.add(activeWorkspaceToolSpecification());
        specifications.add(listWorkspacesToolSpecification());
        for (ToolMethodScanner.ScannedTool tool : toolMethodScanner.scan(toolBeans)) {
            ToolSpecification spec = tool.specification();
            Map<String, Object> inputSchema = spec.parameters() == null
                    ? Map.of("type", "object")
                    : JsonSchemaElementUtils.toMap(spec.parameters());
            McpSchema.Tool mcpTool = McpSchema.Tool.builder(spec.name(), withWorkspaceIdArgument(inputSchema))
                    .description(spec.description())
                    .annotations(McpSchema.ToolAnnotations.builder().readOnlyHint(tool.readOnly()).build())
                    .build();
            DefaultToolExecutor executor = new DefaultToolExecutor(tool.bean(), tool.method());
            specifications.add(McpStatelessServerFeatures.SyncToolSpecification.builder()
                    .tool(mcpTool)
                    .callHandler((transportContext, request) ->
                            execute(spec.name(), executor, transportContext, request))
                    .build());
        }
        return specifications;
    }

    private McpStatelessServerFeatures.SyncToolSpecification doctrineToolSpecification() {
        McpSchema.Tool doctrineTool = McpSchema.Tool.builder(DOCTRINE_TOOL_NAME, Map.of("type", "object"))
                .description(DOCTRINE_TOOL_DESCRIPTION)
                .annotations(McpSchema.ToolAnnotations.builder().readOnlyHint(true).build())
                .build();
        return McpStatelessServerFeatures.SyncToolSpecification.builder()
                .tool(doctrineTool)
                .callHandler((transportContext, request) -> McpSchema.CallToolResult.builder()
                        .addTextContent(promptLoader.get(PromptKey.MODELING_DOCTRINE))
                        .isError(false)
                        .build())
                .build();
    }

    private McpStatelessServerFeatures.SyncToolSpecification refreshToolSpecification() {
        McpSchema.Tool refreshTool = McpSchema.Tool.builder(REFRESH_TOOL_NAME, workspaceIdOnlySchema())
                .description(REFRESH_TOOL_DESCRIPTION)
                .annotations(McpSchema.ToolAnnotations.builder().readOnlyHint(true).build())
                .build();
        return McpStatelessServerFeatures.SyncToolSpecification.builder()
                .tool(refreshTool)
                .callHandler((transportContext, request) -> {
                    McpWorkspaceResolver.Resolution resolution = resolveWorkspace(transportContext, request);
                    if (resolution.failed()) {
                        return error(resolution.error());
                    }
                    progressPublisher.publish(resolution.workspaceId(), ProgressEvent.of(REFRESH_EVENT_TYPE, null));
                    return McpSchema.CallToolResult.builder()
                            .addTextContent("Refresh signal sent — the m.model.air UI reloads the workspace tree " +
                                    "if it is open.")
                            .isError(false)
                            .build();
                })
                .build();
    }

    private McpStatelessServerFeatures.SyncToolSpecification activeWorkspaceToolSpecification() {
        McpSchema.Tool activeWorkspaceTool = McpSchema.Tool.builder(
                ACTIVE_WORKSPACE_TOOL_NAME,
                workspaceIdOnlySchema())
                .description(ACTIVE_WORKSPACE_TOOL_DESCRIPTION)
                .annotations(McpSchema.ToolAnnotations.builder().readOnlyHint(true).build())
                .build();
        return McpStatelessServerFeatures.SyncToolSpecification.builder()
                .tool(activeWorkspaceTool)
                .callHandler((transportContext, request) -> {
                    McpWorkspaceResolver.Resolution resolution = resolveWorkspace(transportContext, request);
                    if (resolution.failed()) {
                        return error(resolution.error());
                    }
                    return McpSchema.CallToolResult.builder()
                            .addTextContent("Active workspace: " + resolution.workspaceId())
                            .isError(false)
                            .build();
                })
                .build();
    }

    private McpStatelessServerFeatures.SyncToolSpecification listWorkspacesToolSpecification() {
        McpSchema.Tool listWorkspacesTool = McpSchema.Tool.builder(LIST_WORKSPACES_TOOL_NAME, Map.of("type", "object"))
                .description(LIST_WORKSPACES_TOOL_DESCRIPTION)
                .annotations(McpSchema.ToolAnnotations.builder().readOnlyHint(true).build())
                .build();
        return McpStatelessServerFeatures.SyncToolSpecification.builder()
                .tool(listWorkspacesTool)
                .callHandler((transportContext, request) -> {
                    try {
                        McpWorkspaceResolver.Resolution resolution = resolveWorkspace(transportContext, request);
                        if (resolution.failed()) {
                            return error(resolution.error());
                        }
                        MerlinContext merlinContext = findContextWithToken(resolution);
                        if (merlinContext == null) {
                            return error(missingTokenText(resolution.workspaceId()));
                        }
                        List<RemoteWorkspaceEntry> workspaces =
                                runInContext(merlinContext, remoteWorkspaceService::fetchWorkspaces);
                        return McpSchema.CallToolResult.builder()
                                .addTextContent(describeWorkspaces(workspaces, resolution.boundWorkspaceId()))
                                .isError(false)
                                .build();
                    } catch (Exception e) {
                        log.warn("MCP tool {} threw: {}", LIST_WORKSPACES_TOOL_NAME, e.toString());
                        return error(failureText(LIST_WORKSPACES_TOOL_NAME, e.getMessage()));
                    }
                })
                .build();
    }

    private McpSchema.CallToolResult execute(String toolName, DefaultToolExecutor executor,
                                             McpTransportContext transportContext, McpSchema.CallToolRequest request) {
        try {
            Map<String, Object> arguments = copyArguments(request.arguments());
            String requestedWorkspaceId = takeWorkspaceIdArgument(arguments);
            McpWorkspaceResolver.Resolution resolution =
                    workspaceResolver.resolve(transportContext, requestedWorkspaceId);
            if (resolution.failed()) {
                return error(resolution.error());
            }
            MerlinContext merlinContext = findContextWithToken(resolution);
            if (merlinContext == null) {
                return error(missingTokenText(resolution.workspaceId()));
            }
            ToolExecutionRequest executionRequest = ToolExecutionRequest.builder()
                    .id(UUID.randomUUID().toString())
                    .name(toolName)
                    .arguments(serializeArguments(arguments))
                    .build();
            InvocationContext invocationContext = InvocationContext.builder()
                    .chatMemoryId(resolution.workspaceId())
                    .build();
            ToolExecutionResult result = runInContext(merlinContext,
                    () -> executor.executeWithContext(executionRequest, invocationContext));
            if (result.isError()) {
                return error(failureText(toolName, result.resultText()));
            }
            return McpSchema.CallToolResult.builder()
                    .addTextContent(result.resultText())
                    .isError(false)
                    .build();
        } catch (Exception e) {
            log.warn("MCP tool {} threw: {}", toolName, e.toString());
            return error(failureText(toolName, e.getMessage()));
        }
    }

    private McpWorkspaceResolver.Resolution resolveWorkspace(McpTransportContext transportContext,
                                                             McpSchema.CallToolRequest request) {
        return workspaceResolver.resolve(transportContext, takeWorkspaceIdArgument(copyArguments(request.arguments())));
    }

    private MerlinContext findContextWithToken(McpWorkspaceResolver.Resolution resolution) {
        MerlinContext merlinContext = contexts.computeIfAbsent(resolution.workspaceId(), merlinContextFactory::create);
        String latestToken = tokenRegistry.get(resolution.boundWorkspaceId());
        if (latestToken != null) {
            merlinContext.setToken(latestToken);
            merlinContext.setTokenSourceWorkspaceId(resolution.boundWorkspaceId());
        }
        return merlinContext.getToken() == null ? null : merlinContext;
    }

    private static <T> T runInContext(MerlinContext merlinContext, Supplier<T> action) {
        MerlinContextHolder.set(merlinContext);
        try {
            return action.get();
        } finally {
            MerlinContextHolder.clear();
        }
    }

    private static Map<String, Object> copyArguments(Map<String, Object> arguments) {
        return arguments == null ? new LinkedHashMap<>() : new LinkedHashMap<>(arguments);
    }

    private static String takeWorkspaceIdArgument(Map<String, Object> arguments) {
        Object workspaceId = arguments.remove(WORKSPACE_ID_ARGUMENT);
        return workspaceId == null ? null : workspaceId.toString();
    }

    private static Map<String, Object> workspaceIdOnlySchema() {
        return withWorkspaceIdArgument(Map.of("type", "object"));
    }

    private static Map<String, Object> withWorkspaceIdArgument(Map<String, Object> inputSchema) {
        Map<String, Object> schema = new LinkedHashMap<>(inputSchema);
        Map<String, Object> properties = new LinkedHashMap<>();
        if (schema.get("properties") instanceof Map<?, ?> existingProperties) {
            existingProperties.forEach((name, definition) -> properties.put(String.valueOf(name), definition));
        }
        properties.put(WORKSPACE_ID_ARGUMENT,
                Map.of("type", "string", "description", WORKSPACE_ID_ARGUMENT_DESCRIPTION));
        schema.put("properties", properties);
        return schema;
    }

    private static String describeWorkspaces(List<RemoteWorkspaceEntry> workspaces, String boundWorkspaceId) {
        if (workspaces.isEmpty()) {
            return "No workspaces are available for this account.";
        }
        return workspaces.stream() //
                .map(workspace -> describeWorkspace(workspace, boundWorkspaceId)) //
                .collect(Collectors.joining("\n"));
    }

    private static String describeWorkspace(RemoteWorkspaceEntry workspace, String boundWorkspaceId) {
        String line = workspace.id() + "  " + workspace.name() + "  [" + workspace.type() + "]";
        return workspace.id().equals(boundWorkspaceId) ? line + "  (open in m.model.air)" : line;
    }

    private String serializeArguments(Map<String, Object> arguments) throws Exception {
        if (arguments.isEmpty()) {
            return "{}";
        }
        return objectMapper.writeValueAsString(arguments);
    }

    private static String missingTokenText(String workspaceId) {
        return "No Merlin token synced for workspace '" + workspaceId
                + "' — open the workspace in m.model.air so it syncs a token, then retry.";
    }

    private static String failureText(String toolName, String message) {
        return "Tool '" + toolName + "' failed: " + message
                + ". Decide whether to retry, try a different approach, or tell the user.";
    }

    private static McpSchema.CallToolResult error(String message) {
        return McpSchema.CallToolResult.builder()
                .isError(true)
                .addTextContent(message)
                .build();
    }
}
