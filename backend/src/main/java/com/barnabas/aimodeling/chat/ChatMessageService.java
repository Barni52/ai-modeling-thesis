package com.barnabas.aimodeling.chat;

import com.barnabas.aimodeling.platform.llm.prompt.PromptKey;
import com.barnabas.aimodeling.platform.llm.prompt.PromptLoader;
import com.barnabas.aimodeling.platform.llm.provider.ChatModelFactory;
import com.barnabas.aimodeling.platform.llm.provider.ModelSelection;
import com.barnabas.aimodeling.platform.merlin.context.MerlinContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;

@Service
public class ChatMessageService {

    private static final Logger log = LoggerFactory.getLogger(ChatMessageService.class);

    private final ChatService chatService;
    private final PromptLoader promptLoader;
    private final ChatModelFactory chatModelFactory;
    private final RuleReferenceResolver ruleReferenceResolver;

    public ChatMessageService(ChatService chatService, PromptLoader promptLoader, ChatModelFactory chatModelFactory,
                              RuleReferenceResolver ruleReferenceResolver) {
        this.chatService = chatService;
        this.promptLoader = promptLoader;
        this.chatModelFactory = chatModelFactory;
        this.ruleReferenceResolver = ruleReferenceResolver;
    }

    public ChatMessage generateResponse(
            String projectId,
            ChatMessage chatMessages,
            ModelSelection selection,
            ChatMode mode,
            MerlinContext merlinContext) {
        String systemPrompt = promptLoader.get(PromptKey.BASIC_CHAT)
                + "\n" + promptLoader.get(PromptKey.MODELING_DOCTRINE)
                + "\n" + promptLoader.get(PromptKey.RULE_GRAMMAR)
                + "\n" + promptLoader.get(PromptKey.CHAT_MECHANICS);
        String userText = chatMessages.getContent();

        ChatResult result;
        if (chatModelFactory.supportsStreaming(selection)) {
            CompletableFuture<ChatResult> future = chatService.getAIResponseStreamingAsync(
                    projectId, systemPrompt, userText, selection, mode, merlinContext);
            try {
                result = future.get();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                log.warn("Streaming chat interrupted projectId={}", projectId);
                return ChatMessage.ofError("The AI request was interrupted.", "UNKNOWN", true);
            } catch (ExecutionException e) {
                log.error("Streaming chat future failed projectId={}", projectId, e.getCause());
                return ChatMessage.ofError("Something went wrong while talking to the AI.", "UNKNOWN", true);
            }
        } else {
            result = chatService.getAIResponse(projectId, systemPrompt, userText, selection, mode, merlinContext);
        }

        if (result.isOk()) {
            ChatMessage message = ChatMessage.ofServer(result.text());
            message.setReferencedRules(ruleReferenceResolver.resolve(result.text()));
            return message;
        }
        return ChatMessage.ofError(result.userMessage(), result.kind().name(), result.kind().retryable());
    }
}
