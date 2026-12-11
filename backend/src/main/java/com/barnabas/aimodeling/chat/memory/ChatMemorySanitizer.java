package com.barnabas.aimodeling.chat.memory;

import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.ToolExecutionResultMessage;
import dev.langchain4j.data.message.UserMessage;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ChatMemorySanitizer {

    private static final String INTERRUPTED_PAYLOAD =
            "Tool execution was interrupted before a result could be produced. Treat as failed and decide whether to " +
                    "retry, try a different approach, or tell the user.";

    private static final String ELIDED_PAYLOAD =
            "[result omitted to save tokens — call the tool again if you need this data]";

    private ChatMemorySanitizer() {
    }

    public static List<ChatMessage> elideStaleToolResults(Collection<? extends ChatMessage> messages) {
        if (messages == null || messages.isEmpty()) {
            return messages == null ? new ArrayList<>() : new ArrayList<>(messages);
        }
        List<ChatMessage> list = new ArrayList<>(messages);
        int lastFinalAiIdx = -1;
        for (int i = list.size() - 1; i >= 0; i--) {
            if (isFinalAiTextMessage(list.get(i))) {
                lastFinalAiIdx = i;
                break;
            }
        }
        if (lastFinalAiIdx < 0) {
            return list;
        }
        List<ChatMessage> result = new ArrayList<>(list.size());
        for (int i = 0; i < list.size(); i++) {
            ChatMessage m = list.get(i);
            if (i < lastFinalAiIdx && m instanceof ToolExecutionResultMessage tr
                    && !ELIDED_PAYLOAD.equals(tr.text())) {
                result.add(ToolExecutionResultMessage.from(tr.id(), tr.toolName(), ELIDED_PAYLOAD));
            } else {
                result.add(m);
            }
        }
        return result;
    }

    public static List<ChatMessage> pruneStaleToolRounds(Collection<? extends ChatMessage> messages) {
        if (messages == null || messages.isEmpty()) {
            return messages == null ? new ArrayList<>() : new ArrayList<>(messages);
        }
        List<ChatMessage> list = new ArrayList<>(messages);
        int lastFinalAiIdx = -1;
        for (int i = list.size() - 1; i >= 0; i--) {
            if (isFinalAiTextMessage(list.get(i))) {
                lastFinalAiIdx = i;
                break;
            }
        }
        if (lastFinalAiIdx < 0) {
            return list;
        }
        List<ChatMessage> result = new ArrayList<>(list.size());
        for (int i = 0; i < list.size(); i++) {
            ChatMessage m = list.get(i);
            if (i < lastFinalAiIdx
                    && (m instanceof ToolExecutionResultMessage
                        || (m instanceof AiMessage ai && hasToolCalls(ai)))) {
                continue;
            }
            result.add(m);
        }
        return result;
    }

    private static boolean isFinalAiTextMessage(ChatMessage m) {
        if (!(m instanceof AiMessage ai)) {
            return false;
        }
        String text = ai.text();
        if (text == null || text.isBlank()) {
            return false;
        }
        List<ToolExecutionRequest> reqs = ai.toolExecutionRequests();
        return reqs == null || reqs.isEmpty();
    }

    public static List<ChatMessage> sanitize(Collection<? extends ChatMessage> messages) {
        if (messages == null) {
            return new ArrayList<>();
        }
        if (messages.isEmpty()) {
            return new ArrayList<>();
        }
        List<ChatMessage> result = new ArrayList<>(messages.size() + 4);
        Map<String, String> pending = new LinkedHashMap<>();
        for (ChatMessage msg : messages) {
            if (msg == null) {
                continue;
            }
            if (msg instanceof AiMessage ai && hasToolCalls(ai)) {
                flushPending(result, pending);
                result.add(ai);
                for (ToolExecutionRequest req : ai.toolExecutionRequests()) {
                    if (req == null) {
                        continue;
                    }
                    String id = req.id();
                    if (id != null && !id.isBlank()) {
                        String name = req.name() == null ? "unknown_tool" : req.name();
                        pending.put(id, name);
                    }
                }
            } else if (msg instanceof ToolExecutionResultMessage tr) {
                String id = tr.id();
                if (id != null && pending.containsKey(id)) {
                    result.add(tr);
                    pending.remove(id);
                } else if (id == null && !pending.isEmpty()) {
                    Map.Entry<String, String> first = pending.entrySet().iterator().next();
                    String toolName = tr.toolName() == null ? first.getValue() : tr.toolName();
                    String text = tr.text() == null ? INTERRUPTED_PAYLOAD : tr.text();
                    result.add(ToolExecutionResultMessage.from(first.getKey(), toolName, text));
                    pending.remove(first.getKey());
                }
            } else {
                flushPending(result, pending);
                result.add(msg);
            }
        }
        return result;
    }

    public static List<ChatMessage> rollbackInterruptedTail(Collection<? extends ChatMessage> messages) {
        List<ChatMessage> list = sanitize(messages);
        int boundary = -1;
        for (int i = list.size() - 1; i >= 0; i--) {
            ChatMessage m = list.get(i);
            if (m instanceof UserMessage || m instanceof SystemMessage || isFinalAiTextMessage(m)) {
                boundary = i;
                break;
            }
        }
        if (boundary < 0 || boundary == list.size() - 1) {
            return list;
        }
        for (int i = boundary + 1; i < list.size(); i++) {
            ChatMessage m = list.get(i);
            boolean toolish = (m instanceof AiMessage ai && hasToolCalls(ai))
                    || m instanceof ToolExecutionResultMessage;
            if (!toolish) {
                return list;
            }
        }
        return new ArrayList<>(list.subList(0, boundary + 1));
    }

    public static boolean changed(Collection<? extends ChatMessage> input, List<? extends ChatMessage> sanitized) {
        if (input == null) {
            return sanitized != null && !sanitized.isEmpty();
        }
        if (input.size() != sanitized.size()) {
            return true;
        }
        return !sameContents(input, sanitized);
    }

    private static boolean sameContents(
            Collection<? extends ChatMessage> input,
            List<? extends ChatMessage> sanitized) {
        var inputIt = input.iterator();
        var sanitizedIt = sanitized.iterator();
        while (inputIt.hasNext() && sanitizedIt.hasNext()) {
            if (inputIt.next() != sanitizedIt.next()) {
                return false;
            }
        }
        return !inputIt.hasNext() && !sanitizedIt.hasNext();
    }

    private static boolean hasToolCalls(AiMessage ai) {
        List<ToolExecutionRequest> reqs = ai.toolExecutionRequests();
        return reqs != null && !reqs.isEmpty();
    }

    private static void flushPending(List<ChatMessage> result, Map<String, String> pending) {
        if (pending.isEmpty()) {
            return;
        }
        for (Map.Entry<String, String> entry : pending.entrySet()) {
            result.add(ToolExecutionResultMessage.from(entry.getKey(), entry.getValue(), INTERRUPTED_PAYLOAD));
        }
        pending.clear();
    }
}
