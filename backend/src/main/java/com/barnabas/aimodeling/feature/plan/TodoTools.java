package com.barnabas.aimodeling.feature.plan;

import com.barnabas.aimodeling.platform.merlin.context.MerlinContextHolder;
import com.barnabas.aimodeling.platform.sse.ProgressEvent;
import com.barnabas.aimodeling.platform.sse.ProgressPublisher;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.json.JsonReadFeature;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.SearchBehavior;
import dev.langchain4j.agent.tool.Tool;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
public class TodoTools {

    private static final Logger log = LoggerFactory.getLogger(TodoTools.class);
    private static final Set<String> VALID_STATUSES = Set.of("pending", "active", "done");

    private final ProgressPublisher progressPublisher;
    private final ObjectMapper objectMapper = JsonMapper.builder()
            .enable(JsonReadFeature.ALLOW_UNQUOTED_FIELD_NAMES)
            .enable(JsonReadFeature.ALLOW_SINGLE_QUOTES)
            .enable(JsonReadFeature.ALLOW_TRAILING_COMMA)
            .build();

    public TodoTools(ProgressPublisher progressPublisher) {
        this.progressPublisher = progressPublisher;
    }

    @Tool(value = "Sets the live execution checklist the user watches while you carry out the plan. Pass the WHOLE " +
            "list every time — this replaces the previous list. Use it in AGENT mode: lay out the short, " +
            "high-level steps before you start, then call it again to update statuses as you progress. Each item is " +
            "{\"label\": short step text, \"status\": one of \"pending\", \"active\", \"done\"}. Keep exactly one " +
            "step \"active\" at a time and mark steps \"done\" as you finish them.",
            searchBehavior = SearchBehavior.ALWAYS_VISIBLE)
    public String updateTodos(@P("A STRICT JSON array of todo items (double-quoted keys and string values), e.g. " +
            "[{\"label\":\"Add Warranty feature\",\"status\":\"active\"},{\"label\":\"Add years " +
            "variable\",\"status\":\"pending\"}]") String todosJson) {
        String workspaceId = MerlinContextHolder.get().getWorkspaceId();
        List<Map<String, Object>> items;
        try {
            items = parse(todosJson);
        } catch (JsonProcessingException e) {
            log.warn("Failed to parse todos JSON: {}", e.toString());
            return "updateTodos failed: the todos argument was not valid JSON (" + e.getOriginalMessage()
                    + "). Pass a strict JSON array with double-quoted keys and values, e.g. "
                    + "[{\"label\":\"Add feature\",\"status\":\"active\"}]. Allowed statuses: pending, active, done.";
        }
        publishTodosUpdated(workspaceId, items);
        return "Updated " + items.size() + " todo item(s).";
    }

    private List<Map<String, Object>> parse(String todosJson) throws JsonProcessingException {
        List<Map<String, Object>> normalized = new ArrayList<>();
        if (todosJson == null || todosJson.isBlank()) {
            return normalized;
        }
        List<Map<String, Object>> raw = objectMapper.readValue(
                todosJson,
                new TypeReference<List<Map<String,
                Object>>>() {});
        for (Map<String, Object> item : raw) {
            Object label = item.get("label");
            if (label == null) {
                continue;
            }
            Object status = item.get("status");
            String statusStr = status == null ? "pending" : status.toString().trim().toLowerCase();
            if (!VALID_STATUSES.contains(statusStr)) {
                statusStr = "pending";
            }
            Map<String, Object> clean = new LinkedHashMap<>();
            clean.put("label", label.toString());
            clean.put("status", statusStr);
            normalized.add(clean);
        }
        return normalized;
    }

    private void publishTodosUpdated(String workspaceId, List<Map<String, Object>> items) {
        try {
            progressPublisher.publish(workspaceId, ProgressEvent.of("todos.updated", null, Map.of("items", items)));
        } catch (RuntimeException e) {
            log.warn("Failed to publish todos.updated: {}", e.toString());
        }
    }
}
