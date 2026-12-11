package com.barnabas.aimodeling.chat;

import com.barnabas.aimodeling.chat.attachment.AttachmentContextMarkers;
import com.barnabas.aimodeling.chat.attachment.AttachmentTextExtractor;
import com.barnabas.aimodeling.chat.cancel.TurnRegistry;
import com.barnabas.aimodeling.chat.memory.ChatMemorySanitizer;
import com.barnabas.aimodeling.chat.persistence.ChatPdfStore;
import com.barnabas.aimodeling.chat.persistence.PdfAttachmentMeta;
import com.barnabas.aimodeling.chat.persistence.PlanDocStore;
import com.barnabas.aimodeling.feature.changelog.ChangeJournalService;
import com.barnabas.aimodeling.feature.changelog.RevertNotice;
import com.barnabas.aimodeling.feature.rule.serializer.RuleSerializationService;
import com.barnabas.aimodeling.platform.llm.provider.ModelSelection;
import com.barnabas.aimodeling.platform.llm.provider.Provider;
import com.barnabas.aimodeling.platform.mcp.McpProperties;
import com.barnabas.aimodeling.platform.mcp.McpUserBinding;
import com.barnabas.aimodeling.platform.merlin.auth.MerlinTokenRegistry;
import com.barnabas.aimodeling.platform.merlin.context.MerlinContext;
import com.barnabas.aimodeling.platform.merlin.context.MerlinContextFactory;
import com.barnabas.aimodeling.platform.sse.ProgressEvent;
import com.barnabas.aimodeling.platform.sse.ProgressPublisher;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.memory.chat.ChatMemoryProvider;
import dev.langchain4j.store.memory.chat.ChatMemoryStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.task.AsyncTaskExecutor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.async.DeferredResult;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/messages")
@CrossOrigin(origins = "*", allowedHeaders = "*")
public class ChatController {

    private static final Logger log = LoggerFactory.getLogger(ChatController.class);
    private static final long DEFERRED_TIMEOUT_MS = Long.MAX_VALUE;

    private final ChatMessageService chatService;
    private final MerlinTokenRegistry tokenRegistry;
    private final MerlinContextFactory merlinContextFactory;
    private final ChatMemoryProvider chatMemoryProvider;
    private final RuleSerializationService ruleSerializationService;
    private final AsyncTaskExecutor taskExecutor;
    private final ChatPdfStore chatPdfStore;
    private final AttachmentTextExtractor attachmentTextExtractor;
    private final TurnRegistry turnRegistry;
    private final ChatMemoryStore chatMemoryStore;
    private final RuleReferenceResolver ruleReferenceResolver;
    private final PlanDocStore planDocStore;
    private final ProgressPublisher progressPublisher;
    private final McpUserBinding mcpUserBinding;
    private final McpProperties mcpProperties;
    private final ChangeJournalService changeJournalService;

    public ChatController(ChatMessageService chatService, MerlinTokenRegistry tokenRegistry,
                          MerlinContextFactory merlinContextFactory,
                          ChatMemoryProvider chatMemoryProvider, RuleSerializationService ruleSerializationService,
                          AsyncTaskExecutor taskExecutor, ChatPdfStore chatPdfStore,
                          AttachmentTextExtractor attachmentTextExtractor, TurnRegistry turnRegistry,
                          ChatMemoryStore chatMemoryStore, RuleReferenceResolver ruleReferenceResolver,
                          PlanDocStore planDocStore, ProgressPublisher progressPublisher,
                          McpUserBinding mcpUserBinding, McpProperties mcpProperties,
                          ChangeJournalService changeJournalService) {
        this.chatService = chatService;
        this.tokenRegistry = tokenRegistry;
        this.merlinContextFactory = merlinContextFactory;
        this.chatMemoryProvider = chatMemoryProvider;
        this.ruleSerializationService = ruleSerializationService;
        this.taskExecutor = taskExecutor;
        this.chatPdfStore = chatPdfStore;
        this.attachmentTextExtractor = attachmentTextExtractor;
        this.turnRegistry = turnRegistry;
        this.chatMemoryStore = chatMemoryStore;
        this.ruleReferenceResolver = ruleReferenceResolver;
        this.planDocStore = planDocStore;
        this.progressPublisher = progressPublisher;
        this.mcpUserBinding = mcpUserBinding;
        this.mcpProperties = mcpProperties;
        this.changeJournalService = changeJournalService;
    }

    @PostMapping(value = "/{workspaceId}/send", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public DeferredResult<ChatMessage> sendMessage(
        @PathVariable String workspaceId,
        @RequestPart("message") String messageString,
        @RequestPart(value = "files", required = false) List<MultipartFile> files,
        @RequestPart(value = "provider", required = false) String provider,
        @RequestPart(value = "modelName", required = false) String modelName,
        @RequestPart(value = "modeId", required = false) String modeId) throws Exception {

        ObjectMapper objectMapper = new ObjectMapper();
        ChatMessage message = objectMapper.readValue(messageString, ChatMessage.class);
        String journalPrompt = message.getContent();

        List<AttachmentBlob> attachments = readAttachments(files);
        String attachmentContext = attachmentTextExtractor.extractToContext(attachments.stream()
            .map(b -> new AttachmentTextExtractor.NamedAttachment(b.filename(), b.contentType(), b.bytes()))
            .collect(Collectors.toList()));
        if (!attachmentContext.isEmpty()) {
            String original = message.getContent() == null ? "" : message.getContent();
            message.setContent(attachmentContext + AttachmentContextMarkers.USER_MARKER + original);
        }

        ModelSelection selection = parseSelection(provider, modelName);
        ChatMode mode = ChatMode.fromIdSafe(modeId);

        DeferredResult<ChatMessage> deferred = new DeferredResult<>(DEFERRED_TIMEOUT_MS);
        deferred.onTimeout(() -> deferred.setErrorResult(ChatMessage.ofError(
            "The AI took too long to respond. Please try again.",
            "MODEL_UNAVAILABLE", true)));

        int prevUserCount = countUserMessages(workspaceId);

        MerlinContext merlinContext = merlinContextFactory.create(workspaceId);

        taskExecutor.execute(() -> {
            turnRegistry.begin(workspaceId, merlinContext);
            changeJournalService.beginTurn(workspaceId, journalPrompt);
            boolean rolledBack = false;
            try {
                healDanglingToolCalls(workspaceId);
                List<dev.langchain4j.data.message.ChatMessage> preTurnSnapshot =
                    List.copyOf(chatMemoryStore.getMessages(workspaceId));
                ChatMessage response = chatService.generateResponse(
                        workspaceId,
                        message,
                        selection,
                        mode,
                        merlinContext);
                if (merlinContext.isCancelled()) {
                    chatMemoryStore.updateMessages(workspaceId, new ArrayList<>(preTurnSnapshot));
                    rolledBack = true;
                    changeJournalService.abortTurn(workspaceId);
                    deferred.setResult(ChatMessage.ofRolledBack());
                } else {
                    deferred.setResult(response);
                    changeJournalService.completeTurn(workspaceId, merlinContext);
                }
            } catch (Exception e) {
                log.error("Unhandled exception while generating chat response", e);
                changeJournalService.abortTurn(workspaceId);
                deferred.setResult(ChatMessage.ofError(
                    "Something went wrong on our end. Please try again.",
                    "UNKNOWN", true));
            } finally {
                turnRegistry.end(workspaceId, merlinContext);
                if (!rolledBack) {
                    persistAttachmentsForLatestUserMessage(workspaceId, prevUserCount, attachments);
                }
            }
        });

        return deferred;
    }

    @PostMapping("/{workspaceId}/stop")
    public ResponseEntity<Void> stop(@PathVariable String workspaceId) {
        boolean stopped = turnRegistry.requestStop(workspaceId);
        if (stopped) {
            log.info("Stop requested for workspace {}", workspaceId);
            return ResponseEntity.accepted().build();
        }
        return ResponseEntity.noContent().build();
    }

    private void persistAttachmentsForLatestUserMessage(
            String workspaceId,
            int prevUserCount,
            List<AttachmentBlob> blobs) {
        if (blobs.isEmpty()) {
            return;
        }
        int newUserCount = countUserMessages(workspaceId);
        if (newUserCount <= prevUserCount) {
            return;
        }
        int ordinal = prevUserCount;
        for (AttachmentBlob blob : blobs) {
            try {
                chatPdfStore.save(workspaceId, ordinal, blob.filename(), blob.contentType(), blob.bytes());
            } catch (RuntimeException e) {
                log.warn(
                        "Failed to persist attachment '{}' for workspace {}: {}",
                        blob.filename(),
                        workspaceId,
                        e.toString());
            }
        }
    }

    private void healDanglingToolCalls(String workspaceId) {
        try {
            List<dev.langchain4j.data.message.ChatMessage> current = chatMemoryStore.getMessages(workspaceId);
            List<dev.langchain4j.data.message.ChatMessage> repaired =
                    ChatMemorySanitizer.rollbackInterruptedTail(current);
            if (ChatMemorySanitizer.changed(current, repaired)) {
                chatMemoryStore.updateMessages(workspaceId, repaired);
                log.info("Rolled back an interrupted turn's incomplete tool rounds for workspace {}", workspaceId);
            }
        } catch (RuntimeException e) {
            log.warn("Failed to heal dangling tool calls for workspace {}: {}", workspaceId, e.toString());
        }
    }

    private ModelSelection parseSelection(String provider, String modelName) {
        Provider p = null;
        if (provider != null && !provider.isBlank()) {
            try {
                p = Provider.valueOf(provider.trim().toUpperCase());
            } catch (IllegalArgumentException e) {
                log.warn("Unknown provider '{}', falling back to default", provider);
            }
        }
        String name = (modelName != null && !modelName.isBlank()) ? modelName.trim() : null;
        if (p == null && name == null) {
            return null;
        }
        return new ModelSelection(p, name);
    }

    @ExceptionHandler(Exception.class)
    public ChatMessage handleUnexpected(Exception e) {
        log.error("Unhandled exception in chat endpoint", e);
        return ChatMessage.ofError(
            "Something went wrong on our end. Please try again.",
            "UNKNOWN",
            true);
    }

    @GetMapping("/{workspaceId}/history")
    public List<ChatMessage> getHistory(@PathVariable String workspaceId) {
        Map<Integer, List<String>> filenamesByOrdinal = chatPdfStore.listMetaByWorkspace(workspaceId).stream()
            .collect(Collectors.groupingBy(
            PdfAttachmentMeta::userMsgOrdinal,
            LinkedHashMap::new,
            Collectors.mapping(PdfAttachmentMeta::filename, Collectors.toList())));
        List<dev.langchain4j.data.message.ChatMessage> raw = chatMemoryProvider.get(workspaceId).messages();
        List<ChatMessage> result = new ArrayList<>(raw.size());
        int userOrdinal = 0;
        int idx = 0;
        for (dev.langchain4j.data.message.ChatMessage m : raw) {
            ChatMessage ui = convertToUiFormat(m);
            idx++;
            if (ui == null || ui.getContent() == null) {
                if (m instanceof UserMessage) {
                    userOrdinal++;
                }
                continue;
            }
            ui.setTime(idx * 1000L);
            if (m instanceof UserMessage) {
                List<String> names = filenamesByOrdinal.get(userOrdinal);
                if (names != null && !names.isEmpty()) {
                    ui.setFileNames(names);
                }
                userOrdinal++;
            } else {
                ui.setReferencedRules(ruleReferenceResolver.resolve(ui.getContent()));
            }
            result.add(ui);
        }
        return result;
    }

    @DeleteMapping("/{workspaceId}/history")
    public ResponseEntity<Void> clearHistory(@PathVariable String workspaceId) {
        chatMemoryProvider.get(workspaceId).clear();
        changeJournalService.clearWorkspace(workspaceId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{workspaceId}/plan")
    public Map<String, String> getPlan(@PathVariable String workspaceId) {
        return Map.of("markdown", planDocStore.getPlan(workspaceId));
    }

    @DeleteMapping("/{workspaceId}/plan")
    public ResponseEntity<Void> clearPlan(@PathVariable String workspaceId) {
        planDocStore.clearPlan(workspaceId);
        try {
            progressPublisher.publish(workspaceId, ProgressEvent.of("plan.updated", null, Map.of("markdown", "")));
        } catch (RuntimeException e) {
            log.warn("Failed to publish plan.updated on clear for workspace {}: {}", workspaceId, e.toString());
        }
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{workspaceId}/pdfs/{filename}")
    public ResponseEntity<byte[]> getPdf(@PathVariable String workspaceId, @PathVariable String filename) {
        Optional<byte[]> bytes = chatPdfStore.loadBytes(workspaceId, filename);
        if (bytes.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
        return ResponseEntity.ok()
            .contentType(resolveContentType(workspaceId, filename))
            .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + filename + "\"")
            .body(bytes.get());
    }

    private MediaType resolveContentType(String workspaceId, String filename) {
        String stored = chatPdfStore.listMetaByWorkspace(workspaceId).stream()
            .filter(m -> filename.equals(m.filename()))
            .map(PdfAttachmentMeta::contentType)
            .reduce((first, second) -> second)
            .orElse(null);
        if (stored == null || stored.isBlank()) {
            return MediaType.APPLICATION_OCTET_STREAM;
        }
        try {
            return MediaType.parseMediaType(stored);
        } catch (RuntimeException e) {
            return MediaType.APPLICATION_OCTET_STREAM;
        }
    }

    @PostMapping("/sync")
    public ResponseEntity<String> sync(
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authHeader,
            @RequestBody Map<String,
            String> payload) {
        String token = authHeader.replace("Bearer ", "").trim();

        String workspaceId = payload.get("workspaceId");

        tokenRegistry.put(workspaceId, token);

        String userId = payload.get("userId");
        if (userId == null || userId.isBlank()) {
            return new ResponseEntity<String>(HttpStatus.OK);
        }
        mcpUserBinding.set(userId, workspaceId);
        String mcpUrl = UriComponentsBuilder.fromUriString(mcpProperties.getPublicBaseUrl())
            .path("/mcp")
            .queryParam("user", userId.trim())
            .encode()
            .build()
            .toUriString();
        return ResponseEntity.ok(mcpUrl);
    }

    @PostMapping("/{workspaceId}/refresh-token")
    public ResponseEntity<Void> refreshToken(@PathVariable String workspaceId,
                                             @RequestHeader(HttpHeaders.AUTHORIZATION) String authHeader) {
        String token = authHeader.replace("Bearer ", "").trim();
        tokenRegistry.put(workspaceId, token);
        return ResponseEntity.noContent().build();
    }

    private ChatMessage convertToUiFormat(dev.langchain4j.data.message.ChatMessage message) {
        String role = "system";
        ChatMessage newMessage = new ChatMessage();

        if (message instanceof UserMessage) {
            String text = ((UserMessage) message).singleText();
            if (RevertNotice.isNotice(text)) {
                newMessage.setContent(RevertNotice.strip(text));
                newMessage.setSenderType("revert");
                return newMessage;
            }
            role = "user";
            newMessage.setContent(stripAttachmentContext(text));

        } else if (message instanceof AiMessage ai) {
            if (ai.toolExecutionRequests() != null && !ai.toolExecutionRequests().isEmpty()) {
                return null;
            }
            role = "server";
            newMessage.setContent(FinalAnswerMarker.strip(ai.text()));
        } else if (message instanceof SystemMessage) {
            return null;
        }

        newMessage.setSenderType(role);

        return newMessage;
    }

    private String stripAttachmentContext(String content) {
        if (content == null) {
            return null;
        }
        if (!content.startsWith(AttachmentContextMarkers.HEADER_PREFIX)
            && !content.startsWith(AttachmentContextMarkers.ELIDED_PREFIX)) {
            return content;
        }
        int idx = content.lastIndexOf(AttachmentContextMarkers.USER_MARKER);
        if (idx < 0) {
            return content;
        }
        return content.substring(idx + AttachmentContextMarkers.USER_MARKER.length());
    }

    private int countUserMessages(String workspaceId) {
        try {
            List<dev.langchain4j.data.message.ChatMessage> msgs = chatMemoryProvider.get(workspaceId).messages();
            int count = 0;
            for (dev.langchain4j.data.message.ChatMessage m : msgs) {
                if (m instanceof UserMessage) {
                    count++;
                }
            }
            return count;
        } catch (RuntimeException e) {
            log.warn("Failed to count user messages for {}: {}", workspaceId, e.toString());
            return 0;
        }
    }

    private List<AttachmentBlob> readAttachments(List<MultipartFile> files) {
        if (files == null || files.isEmpty()) {
            return List.of();
        }

        List<AttachmentBlob> blobs = new ArrayList<>();
        for (MultipartFile file : files) {
            String name = file.getOriginalFilename();
            byte[] bytes;
            try {
                bytes = file.getBytes();
            } catch (Exception e) {
                log.warn("Failed to read bytes from upload '{}': {}", name, e.toString());
                continue;
            }
            String contentType = file.getContentType();
            blobs.add(new AttachmentBlob(name,
                contentType == null ? MediaType.APPLICATION_OCTET_STREAM_VALUE : contentType, bytes));
        }
        return blobs;
    }

    private record AttachmentBlob(String filename, String contentType, byte[] bytes) {}
}
