package com.barnabas.aimodeling.chat;

import com.barnabas.aimodeling.chat.cancel.CancelSupport;
import com.barnabas.aimodeling.chat.cancel.TurnCancelledException;
import com.barnabas.aimodeling.chat.persistence.PlanDocStore;
import com.barnabas.aimodeling.feature.changelog.ChangeJournalService;
import com.barnabas.aimodeling.feature.checker.WorkspaceCheckerTools;
import com.barnabas.aimodeling.feature.config.ConfigTools;
import com.barnabas.aimodeling.feature.localization.LocalizationTools;
import com.barnabas.aimodeling.feature.plan.PlanTools;
import com.barnabas.aimodeling.feature.plan.TodoTools;
import com.barnabas.aimodeling.feature.product.ProductStructureTools;
import com.barnabas.aimodeling.feature.regressiontest.RegressionTestTools;
import com.barnabas.aimodeling.feature.rule.RuleModelingTools;
import com.barnabas.aimodeling.feature.structuralrule.StructuralRuleTools;
import com.barnabas.aimodeling.feature.workspace.WorkspaceTools;
import com.barnabas.aimodeling.platform.llm.provider.ChatModelFactory;
import com.barnabas.aimodeling.platform.llm.provider.MissingApiKeyException;
import com.barnabas.aimodeling.platform.llm.provider.ModelSelection;
import com.barnabas.aimodeling.platform.llm.provider.ProviderDisabledException;
import com.barnabas.aimodeling.platform.llm.tools.ToolMethodScanner;
import com.barnabas.aimodeling.platform.llm.tools.ToolProgressListener;
import com.barnabas.aimodeling.platform.merlin.context.MerlinContext;
import com.barnabas.aimodeling.platform.merlin.context.MerlinContextHolder;
import com.barnabas.aimodeling.platform.sse.ProgressEvent;
import com.barnabas.aimodeling.platform.sse.ProgressPublisher;
import dev.langchain4j.agent.tool.ToolSpecification;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.ToolExecutionResultMessage;
import dev.langchain4j.exception.AuthenticationException;
import dev.langchain4j.exception.InternalServerException;
import dev.langchain4j.exception.InvalidRequestException;
import dev.langchain4j.exception.LangChain4jException;
import dev.langchain4j.exception.ModelNotFoundException;
import dev.langchain4j.exception.RateLimitException;
import dev.langchain4j.memory.ChatMemory;
import dev.langchain4j.memory.chat.ChatMemoryProvider;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.model.chat.response.StreamingHandle;
import dev.langchain4j.service.AiServices;
import dev.langchain4j.service.TokenStream;
import dev.langchain4j.service.tool.DefaultToolExecutor;
import dev.langchain4j.service.tool.ToolErrorHandlerResult;
import dev.langchain4j.service.tool.ToolExecutor;
import dev.langchain4j.service.tool.search.ToolSearchStrategy;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

@Service
public class ChatService {

    private static final Logger log = LoggerFactory.getLogger(ChatService.class);
    private static final long DELTA_WINDOW_MILLIS = 50L;
    private static final int MAX_TOOL_CALLING_ROUND_TRIPS = 1000;

    private final ChatMemoryProvider chatMemoryProvider;
    private final ProgressPublisher progressPublisher;
    private final ProductStructureTools productStructureTools;
    private final RuleModelingTools ruleModelingTools;
    private final StructuralRuleTools structuralRuleTools;
    private final WorkspaceCheckerTools workspaceCheckerTools;
    private final RegressionTestTools regressionTestTools;
    private final LocalizationTools localizationTools;
    private final ConfigTools configTools;
    private final WorkspaceTools workspaceTools;
    private final PlanTools planTools;
    private final TodoTools todoTools;
    private final PlanDocStore planDocStore;
    private final ToolMethodScanner toolMethodScanner;
    private final ToolProgressListener toolProgressListener;
    private final ChatModelFactory chatModelFactory;
    private final ObjectProvider<ToolSearchStrategy> toolSearchStrategyObjectProvider;
    private final ChangeJournalService changeJournalService;
    private final ScheduledExecutorService deltaScheduler;

    public ChatService(
            ChatMemoryProvider chatMemoryProvider,
            ProductStructureTools productStructureTools,
            RuleModelingTools ruleModelingTools,
            StructuralRuleTools structuralRuleTools,
            WorkspaceCheckerTools workspaceCheckerTools,
            ToolProgressListener toolProgressListener,
            ProgressPublisher progressPublisher, RegressionTestTools regressionTestTools,
            LocalizationTools localizationTools,
            ConfigTools configTools,
            WorkspaceTools workspaceTools,
            PlanTools planTools,
            TodoTools todoTools,
            PlanDocStore planDocStore,
            ToolMethodScanner toolMethodScanner,
            ChatModelFactory chatModelFactory,
            ObjectProvider<ToolSearchStrategy> toolSearchStrategyObjectProvider,
            ChangeJournalService changeJournalService) {

        this.chatMemoryProvider = chatMemoryProvider;
        this.progressPublisher = progressPublisher;
        this.productStructureTools = productStructureTools;
        this.ruleModelingTools = ruleModelingTools;
        this.structuralRuleTools = structuralRuleTools;
        this.workspaceCheckerTools = workspaceCheckerTools;
        this.toolProgressListener = toolProgressListener;
        this.regressionTestTools = regressionTestTools;
        this.localizationTools = localizationTools;
        this.configTools = configTools;
        this.workspaceTools = workspaceTools;
        this.planTools = planTools;
        this.todoTools = todoTools;
        this.planDocStore = planDocStore;
        this.toolMethodScanner = toolMethodScanner;
        this.chatModelFactory = chatModelFactory;
        this.toolSearchStrategyObjectProvider = toolSearchStrategyObjectProvider;
        this.changeJournalService = changeJournalService;
        this.deltaScheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "chat-delta-flush");
            t.setDaemon(true);
            return t;
        });
    }

    @PreDestroy
    void shutdown() {
        deltaScheduler.shutdownNow();
    }

    private Assistant buildAssistant(ChatModel model, String channelId, ChatMode mode, MerlinContext merlinContext) {
        var builder = AiServices.builder(Assistant.class)
                .chatModel(model)
                .chatMemoryProvider(chatMemoryProvider)
                .maxToolCallingRoundTrips(MAX_TOOL_CALLING_ROUND_TRIPS);
        attachTools(builder, mode, merlinContext);
        return builder
                .beforeToolExecution(toolProgressListener.before(channelId))
                .afterToolExecution(toolProgressListener.after(channelId))
                .toolExecutionErrorHandler((error, ctx) -> {
                    if (CancelSupport.isCancellation(error)) {
                        throw asRuntime(error);
                    }
                    log.warn("Tool {} threw: {}", ctx.toolExecutionRequest().name(), error.toString());
                    return ToolErrorHandlerResult.text(
                            "Tool '" + ctx.toolExecutionRequest().name()
                                    + "' failed: " + error.getMessage()
                                    + ". Decide whether to retry, try a different approach, or tell the user.");
                })
                .toolArgumentsErrorHandler((error, ctx) -> {
                    if (CancelSupport.isCancellation(error)) {
                        throw asRuntime(error);
                    }
                    log.warn("Tool {} bad arguments: {}", ctx.toolExecutionRequest().name(), error.toString());
                    return ToolErrorHandlerResult.text(
                            "Tool '" + ctx.toolExecutionRequest().name()
                                    + "' got bad arguments: " + error.getMessage()
                                    + ". Re-check the parameters and try again.");
                })
                .hallucinatedToolNameStrategy(req -> {
                    log.warn("LLM hallucinated tool name: {}", req.name());
                    return ToolExecutionResultMessage.from(req,
                            "No such tool: '" + req.name() + "'. Use only the documented tools.");
                })
                .build();
    }

    private StreamingAssistant buildStreamingAssistant(
            StreamingChatModel model,
            String channelId,
            ChatMode mode,
            MerlinContext merlinContext) {
        var builder = AiServices.builder(StreamingAssistant.class)
                .streamingChatModel(model)
                .chatMemoryProvider(chatMemoryProvider)
                .maxToolCallingRoundTrips(MAX_TOOL_CALLING_ROUND_TRIPS);
        attachTools(builder, mode, merlinContext);
        return builder
                .beforeToolExecution(toolProgressListener.before(channelId))
                .afterToolExecution(toolProgressListener.after(channelId))
                .toolExecutionErrorHandler((error, ctx) -> {
                    if (CancelSupport.isCancellation(error)) {
                        throw asRuntime(error);
                    }
                    log.warn("Tool {} threw: {}", ctx.toolExecutionRequest().name(), error.toString());
                    return ToolErrorHandlerResult.text(
                            "Tool '" + ctx.toolExecutionRequest().name()
                                    + "' failed: " + error.getMessage()
                                    + ". Decide whether to retry, try a different approach, or tell the user.");
                })
                .toolArgumentsErrorHandler((error, ctx) -> {
                    if (CancelSupport.isCancellation(error)) {
                        throw asRuntime(error);
                    }
                    log.warn("Tool {} bad arguments: {}", ctx.toolExecutionRequest().name(), error.toString());
                    return ToolErrorHandlerResult.text(
                            "Tool '" + ctx.toolExecutionRequest().name()
                                    + "' got bad arguments: " + error.getMessage()
                                    + ". Re-check the parameters and try again.");
                })
                .hallucinatedToolNameStrategy(req -> {
                    log.warn("LLM hallucinated tool name: {}", req.name());
                    return ToolExecutionResultMessage.from(req,
                            "No such tool: '" + req.name() + "'. Use only the documented tools.");
                })
                .build();
    }

    private void attachTools(AiServices<?> builder, ChatMode mode, MerlinContext merlinContext) {
        builder.tools(toolsFor(mode, merlinContext));
        ToolSearchStrategy strategy = toolSearchStrategyObjectProvider.getIfAvailable();
        if (strategy != null) {
            builder.toolSearchStrategy(strategy);
        }
    }

    private Map<ToolSpecification, ToolExecutor> toolsFor(ChatMode mode, MerlinContext merlinContext) {
        Map<ToolSpecification, ToolExecutor> tools = new LinkedHashMap<>();
        List<Object> beans = List.of(
                productStructureTools,
                ruleModelingTools,
                structuralRuleTools,
                workspaceCheckerTools,
                regressionTestTools,
                localizationTools,
                configTools,
                workspaceTools,
                planTools,
                todoTools);
        for (ToolMethodScanner.ScannedTool tool : toolMethodScanner.scan(beans)) {
            boolean include = switch (mode) {
                case READ -> tool.readOnly();
                case PLAN -> tool.readOnly() || tool.planOnly();
                case AGENT -> true;
            };
            if (!include) continue;
            ToolExecutor delegate = new DefaultToolExecutor(tool.bean(), tool.method());
            boolean readOnly = tool.readOnly();
            ToolExecutor executor = (request, memoryId) -> {
                if (merlinContext.isCancelled()) {
                    throw new TurnCancelledException(merlinContext.getWorkspaceId());
                }
                MerlinContextHolder.set(merlinContext);
                try {
                    String result;
                    if (readOnly) {
                        result = delegate.execute(request, memoryId);
                    } else {
                        changeJournalService.beforeMutatingTool(merlinContext, request);
                        boolean ok = false;
                        try {
                            result = delegate.execute(request, memoryId);
                            ok = true;
                        } finally {
                            changeJournalService.afterMutatingTool(merlinContext, request, ok);
                        }
                    }
                    if (merlinContext.isCancelled()) {
                        throw new TurnCancelledException(merlinContext.getWorkspaceId());
                    }
                    return result;
                } finally {
                    MerlinContextHolder.clear();
                }
            };
            tools.put(tool.specification(), executor);
        }
        return tools;
    }

    private String appendModeDirective(String systemPrompt, ChatMode mode) {
        String base = systemPrompt == null ? "" : systemPrompt;
        String directive = switch (mode) {
            case READ -> "\n\nMode: READ-ONLY. You may only read state via the read tools. Do not propose mutations; " +
                    "if asked to change something, explain you're in read mode.";
            case PLAN -> "\n\nMode: PLAN. You are drafting a plan for the user to review before anything changes. " +
                    "Research the model with the read tools, then write a concise, ordered implementation plan to " +
                    "the plan document using writePlan — a short '## Goal' followed by an ordered list of concrete " +
                    "modeling steps (which products, features, variables, rules, etc. you would create or change). " +
                    "You have NO model-mutation tools in this mode: do not attempt to change the model. Every change " +
                    "to the plan MUST be persisted by calling writePlan with the complete updated document — never " +
                    "describe plan changes only in your chat reply. In your chat reply, briefly summarise the plan " +
                    "and tell the user they can review it via the plan badge and run it with Execute plan.";
            case AGENT -> "\n\nMode: AGENT. You may call mutation tools to modify product, rule, and structural " +
                    "state. If a plan document is present (shown below), follow it: first call updateTodos with a " +
                    "short, high-level checklist mirroring the plan's steps, then work through them, calling " +
                    "updateTodos again to mark each step 'active' when you start it and 'done' when you finish it. " +
                    "If the user asks you to revise the plan rather than execute it, rewrite the plan document by " +
                    "calling writePlan with the complete updated text and do NOT start executing. After making " +
                    "modeling changes, confirm each affected product is configurable with checkModelLoads, following " +
                    "the doctrine's verify-and-stop rules: targeted incremental fixes only, never " +
                    "delete-and-rebuild, and after repeated failures stop and tell the user plainly, with the reason " +
                    "— that is the correct completion, not giving up.";
        };
        return base + directive;
    }

    private void installSystemMessage(String memoryId, String baseSystemPrompt, ChatMode mode) {
        String systemText = appendModeDirective(baseSystemPrompt, mode);
        if (mode == ChatMode.PLAN || mode == ChatMode.AGENT) {
            String plan = planDocStore.getPlan(memoryId);
            if (plan != null && !plan.isBlank()) {
                systemText = systemText + "\n\n--- CURRENT PLAN DOCUMENT ---\n" + plan + "\n--- END PLAN DOCUMENT ---";
            }
        }
        ChatMemory memory = chatMemoryProvider.get(memoryId);
        List<ChatMessage> existing = new ArrayList<>(memory.messages());
        List<ChatMessage> nonSystem = new ArrayList<>(existing.size());
        for (ChatMessage m : existing) {
            if (!(m instanceof SystemMessage)) {
                nonSystem.add(m);
            }
        }
        memory.clear();
        memory.add(SystemMessage.from(systemText));
        for (ChatMessage m : nonSystem) {
            memory.add(m);
        }
    }

    public ChatResult getAIResponse(
            String projectId,
            String combinedSystemPrompt,
            String userText,
            ModelSelection selection,
            ChatMode mode,
            MerlinContext merlinContext) {
        String cleanedUserText = userText.isEmpty() ? "." : userText;
        try {
            installSystemMessage(projectId, combinedSystemPrompt, mode);
            ChatModel model = chatModelFactory.build(selection);
            Assistant assistant = buildAssistant(model, projectId, mode, merlinContext);
            return ChatResult.ok(assistant.chat(projectId, cleanedUserText));
        } catch (RuntimeException e) {
            if (merlinContext.isCancelled() || CancelSupport.isCancellation(e)) {
                log.info("Chat stopped by user projectId={}", projectId);
                publishStopped(projectId, null);
                return ChatResult.ok("");
            }
            ChatErrorKind kind = classify(e);
            return fail(projectId, kind, e);
        }
    }

    public CompletableFuture<ChatResult> getAIResponseStreamingAsync(
            String projectId, String combinedSystemPrompt, String userText,
            ModelSelection selection, ChatMode mode, MerlinContext merlinContext) {
        String channelId = projectId;
        String messageId = UUID.randomUUID().toString();
        String cleanedUserText = userText.isEmpty() ? "." : userText;

        CompletableFuture<ChatResult> future = new CompletableFuture<>();
        AtomicBoolean terminalSent = new AtomicBoolean(false);
        AtomicReference<StreamingHandle> currentHandle = new AtomicReference<>();
        StringBuilder roundText = new StringBuilder();
        DeltaBuffer deltaBuffer = new DeltaBuffer(messageId, channelId, progressPublisher, deltaScheduler);

        try {
            installSystemMessage(projectId, combinedSystemPrompt, mode);
            StreamingChatModel model = chatModelFactory.buildStreaming(selection);
            StreamingAssistant assistant = buildStreamingAssistant(model, channelId, mode, merlinContext);

            TokenStream stream = assistant.chat(projectId, cleanedUserText);
            stream.onPartialResponseWithContext((partial, ctx) -> {
                        currentHandle.set(ctx.streamingHandle());
                        if (merlinContext.isCancelled()) {
                            cancelQuietly(ctx.streamingHandle());
                            return;
                        }
                        String token = partial.text();
                        synchronized (roundText) {
                            roundText.append(token);
                        }
                        deltaBuffer.add(token);
                    })
                    .onPartialThinkingWithContext((thinking, ctx) -> {
                        currentHandle.set(ctx.streamingHandle());
                        if (merlinContext.isCancelled()) {
                            cancelQuietly(ctx.streamingHandle());
                        }
                    })
                    .onPartialToolCallWithContext((toolCall, ctx) -> {
                        currentHandle.set(ctx.streamingHandle());
                        if (merlinContext.isCancelled()) {
                            cancelQuietly(ctx.streamingHandle());
                        }
                    })
                    .onIntermediateResponse(resp -> {
                        synchronized (roundText) {
                            roundText.setLength(0);
                        }
                        deltaBuffer.discard();
                        progressPublisher.publish(channelId, ProgressEvent.of("chat.deltaReset",
                                null,
                                Map.of("messageId", messageId)));
                    })
                    .onCompleteResponse(resp -> {
                        if (!terminalSent.compareAndSet(false, true)) {
                            return;
                        }
                        deltaBuffer.flushAll();
                        String full;
                        synchronized (roundText) {
                            full = roundText.toString();
                        }
                        full = FinalAnswerMarker.strip(full);
                        progressPublisher.publish(channelId, ProgressEvent.of("chat.complete",
                                "Streaming complete",
                                Map.of("messageId", messageId)));
                        future.complete(ChatResult.ok(full));
                    })
                    .onError(t -> {
                        if (!terminalSent.compareAndSet(false, true)) {
                            return;
                        }
                        deltaBuffer.flushAll();
                        if (merlinContext.isCancelled() || CancelSupport.isCancellation(t)) {
                            String partial;
                            synchronized (roundText) {
                                partial = roundText.toString();
                            }
                            partial = FinalAnswerMarker.strip(partial);
                            log.info("Streaming chat stopped by user projectId={}", projectId);
                            publishStopped(channelId, messageId);
                            future.complete(ChatResult.ok(partial));
                            return;
                        }
                        ChatErrorKind kind = classify(t);
                        String techDetail = t.getClass().getSimpleName() + ": " + t.getMessage();
                        log.error(
                                "Streaming chat failed projectId={} kind={} cause={}",
                                projectId,
                                kind,
                                techDetail,
                                t);
                        progressPublisher.publish(channelId, ProgressEvent.of("chat.error",
                                kind.userMessage(),
                                Map.of("messageId", messageId,
                                        "kind", kind.name(),
                                        "retryable", kind.retryable())));
                        try {
                            chatMemoryProvider.get(projectId).add(AiMessage.from("[error] " + kind.userMessage()));
                        } catch (RuntimeException memErr) {
                            log.warn("Failed to append synthetic error message to memory: {}", memErr.toString());
                        }
                        future.complete(ChatResult.fail(kind, techDetail));
                    });

            merlinContext.addCancelListener(() -> {
                cancelQuietly(currentHandle.get());
                if (terminalSent.compareAndSet(false, true)) {
                    deltaBuffer.discard();
                    String partial;
                    synchronized (roundText) {
                        partial = roundText.toString();
                    }
                    log.info("Streaming chat stopped by user (fast path) projectId={}", projectId);
                    publishStopped(channelId, messageId);
                    future.complete(ChatResult.ok(FinalAnswerMarker.strip(partial)));
                }
            });
            if (!merlinContext.isCancelled()) {
                stream.start();
            }
        } catch (RuntimeException e) {
            ChatErrorKind kind = classify(e);
            String techDetail = e.getClass().getSimpleName() + ": " + e.getMessage();
            log.error(
                    "Streaming chat failed before start projectId={} kind={} cause={}",
                    projectId,
                    kind,
                    techDetail,
                    e);
            progressPublisher.publish(channelId, ProgressEvent.of("chat.error",
                    kind.userMessage(),
                    Map.of("messageId", messageId,
                            "kind", kind.name(),
                            "retryable", kind.retryable())));
            try {
                chatMemoryProvider.get(projectId).add(AiMessage.from("[error] " + kind.userMessage()));
            } catch (RuntimeException memErr) {
                log.warn("Failed to append synthetic error message to memory: {}", memErr.toString());
            }
            future.complete(ChatResult.fail(kind, techDetail));
        }

        return future;
    }

    private void publishStopped(String channelId, String messageId) {
        try {
            ProgressEvent event = messageId == null
                    ? ProgressEvent.of("chat.stopped", "Generation stopped")
                    : ProgressEvent.of("chat.stopped", "Generation stopped", Map.of("messageId", messageId));
            progressPublisher.publish(channelId, event);
        } catch (RuntimeException e) {
            log.warn("Failed to publish chat.stopped: {}", e.toString());
        }
    }

    private static void cancelQuietly(StreamingHandle handle) {
        if (handle == null) {
            return;
        }
        try {
            handle.cancel();
        } catch (RuntimeException e) {
            log.debug("Streaming handle cancel not supported: {}", e.toString());
        }
    }

    private static RuntimeException asRuntime(Throwable t) {
        return (t instanceof RuntimeException re) ? re : new RuntimeException(t);
    }

    private ChatErrorKind classify(Throwable t) {
        if (t instanceof MissingApiKeyException) return ChatErrorKind.AUTH;
        if (t instanceof ProviderDisabledException) return ChatErrorKind.BAD_REQUEST;
        if (t instanceof RateLimitException) return ChatErrorKind.RATE_LIMITED;
        if (t instanceof dev.langchain4j.exception.TimeoutException) return ChatErrorKind.MODEL_UNAVAILABLE;
        if (t instanceof InternalServerException) return ChatErrorKind.MODEL_UNAVAILABLE;
        if (t instanceof AuthenticationException) return ChatErrorKind.AUTH;
        if (t instanceof InvalidRequestException) return ChatErrorKind.BAD_REQUEST;
        if (t instanceof ModelNotFoundException) return ChatErrorKind.BAD_REQUEST;
        if (t instanceof LangChain4jException) return ChatErrorKind.MODEL_UNAVAILABLE;
        return ChatErrorKind.UNKNOWN;
    }

    private ChatResult fail(String projectId, ChatErrorKind kind, Throwable cause) {
        String techDetail = cause.getClass().getSimpleName() + ": " + cause.getMessage();
        log.error("Chat failed projectId={} kind={} cause={}", projectId, kind, techDetail, cause);

        try {
            progressPublisher.publish(projectId,
                    ProgressEvent.of("chat.error", kind.userMessage(),
                            Map.of("kind", kind.name(), "retryable", kind.retryable())));
        } catch (RuntimeException sseErr) {
            log.warn("Failed to publish chat.error SSE event: {}", sseErr.toString());
        }

        try {
            chatMemoryProvider.get(projectId).add(AiMessage.from("[error] " + kind.userMessage()));
        } catch (RuntimeException memErr) {
            log.warn("Failed to append synthetic error message to memory: {}", memErr.toString());
        }

        return ChatResult.fail(kind, techDetail);
    }

    private static final class DeltaBuffer {
        private static final String FINAL_MARKER = FinalAnswerMarker.TOKEN;

        private final String messageId;
        private final String channelId;
        private final ProgressPublisher publisher;
        private final ScheduledExecutorService scheduler;
        private final StringBuilder pending = new StringBuilder();
        private final Object lock = new Object();
        private ScheduledFuture<?> scheduled;
        private boolean finalStartPublished;

        DeltaBuffer(
                String messageId,
                String channelId,
                ProgressPublisher publisher,
                ScheduledExecutorService scheduler) {
            this.messageId = messageId;
            this.channelId = channelId;
            this.publisher = publisher;
            this.scheduler = scheduler;
        }

        void add(String token) {
            if (token == null || token.isEmpty()) return;
            synchronized (lock) {
                pending.append(token);
                if (scheduled == null) {
                    scheduled = scheduler.schedule(this::flush, DELTA_WINDOW_MILLIS, TimeUnit.MILLISECONDS);
                }
            }
        }

        void flush() {
            flushInternal(false);
        }

        void flushAll() {
            flushInternal(true);
        }

        private void flushInternal(boolean force) {
            String pre = null;
            String post = null;
            String main = null;
            boolean shouldPublishFinalStart = false;

            synchronized (lock) {
                if (scheduled != null) {
                    scheduled.cancel(false);
                    scheduled = null;
                }
                if (pending.length() == 0) {
                    return;
                }

                if (!finalStartPublished) {
                    int markerIdx = pending.indexOf(FINAL_MARKER);
                    if (markerIdx >= 0) {
                        pre = pending.substring(0, markerIdx);
                        String afterMarker = pending.substring(markerIdx + FINAL_MARKER.length());
                        pending.setLength(0);
                        finalStartPublished = true;
                        shouldPublishFinalStart = true;
                        if (force) {
                            post = afterMarker;
                        } else {
                            int safeLen = findSafeBoundary(afterMarker);
                            post = afterMarker.substring(0, safeLen);
                            pending.append(afterMarker.substring(safeLen));
                        }
                    } else if (force) {
                        main = pending.toString();
                        pending.setLength(0);
                    } else {
                        int safeLen = findSafeBoundary(pending);
                        if (safeLen == 0) {
                            return;
                        }
                        main = pending.substring(0, safeLen);
                        String retained = pending.substring(safeLen);
                        pending.setLength(0);
                        pending.append(retained);
                    }
                } else if (force) {
                    main = pending.toString();
                    pending.setLength(0);
                } else {
                    int safeLen = findSafeBoundary(pending);
                    if (safeLen == 0) {
                        return;
                    }
                    main = pending.substring(0, safeLen);
                    String retained = pending.substring(safeLen);
                    pending.setLength(0);
                    pending.append(retained);
                }
            }

            if (pre != null && !pre.isEmpty()) publishDelta(pre);
            if (shouldPublishFinalStart) publishFinalStart();
            if (post != null && !post.isEmpty()) publishDelta(post);
            if (main != null && !main.isEmpty()) publishDelta(main);
        }

        private void publishDelta(String text) {
            String visible = RuleReferenceMarker.strip(text);
            if (visible == null || visible.isEmpty()) {
                return;
            }
            try {
                publisher.publish(channelId, ProgressEvent.of("chat.delta", null,
                        Map.of("text", visible, "messageId", messageId)));
            } catch (RuntimeException e) {
                LoggerFactory.getLogger(DeltaBuffer.class).warn("Failed to publish chat.delta: {}", e.toString());
            }
        }

        private void publishFinalStart() {
            try {
                publisher.publish(channelId, ProgressEvent.of("chat.finalStart", null,
                        Map.of("messageId", messageId)));
            } catch (RuntimeException e) {
                LoggerFactory.getLogger(DeltaBuffer.class).warn("Failed to publish chat.finalStart: {}", e.toString());
            }
        }

        private static int findSafeBoundary(CharSequence text) {
            String s = text.toString();
            int lastOpen = s.lastIndexOf("⟦");
            if (lastOpen < 0 || s.indexOf("⟧", lastOpen) >= 0) {
                return s.length();
            }
            return lastOpen;
        }

        void discard() {
            synchronized (lock) {
                if (scheduled != null) {
                    scheduled.cancel(false);
                    scheduled = null;
                }
                pending.setLength(0);
                finalStartPublished = false;
            }
        }
    }
}
