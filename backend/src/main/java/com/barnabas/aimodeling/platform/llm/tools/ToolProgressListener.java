package com.barnabas.aimodeling.platform.llm.tools;

import com.barnabas.aimodeling.platform.sse.ProgressEvent;
import com.barnabas.aimodeling.platform.sse.ProgressPublisher;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.service.tool.BeforeToolExecution;
import dev.langchain4j.service.tool.ToolExecution;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.function.Consumer;

@Component
public class ToolProgressListener {

    private static final Logger log = LoggerFactory.getLogger(ToolProgressListener.class);
    private static final TypeReference<Map<String, Object>> ARGS_TYPE = new TypeReference<>() {};

    private final ProgressPublisher publisher;
    private final ObjectMapper mapper = new ObjectMapper();

    public ToolProgressListener(ProgressPublisher publisher) {
        this.publisher = publisher;
    }

    public Consumer<BeforeToolExecution> before(String channelId) {
        return event -> {
            ToolExecutionRequest req = event.request();
            publisher.publish(channelId, ProgressEvent.of(
              "tool." + req.name() + ".start", null, parseArgs(req.arguments())));
        };
    }

    public Consumer<ToolExecution> after(String channelId) {
        return event -> {
            ToolExecutionRequest req = event.request();
            Map<String, Object> data = parseArgs(req.arguments());
            if (event.hasFailed()) {
                publisher.publish(channelId, ProgressEvent.of(
                  "tool." + req.name() + ".error", String.valueOf(event.result()), data));
            } else {
                publisher.publish(channelId, ProgressEvent.of(
                  "tool." + req.name() + ".done", null, data));
            }
        };
    }

    private Map<String, Object> parseArgs(String json) {
        if (json == null || json.isBlank()) return Map.of();
        try {
            return mapper.readValue(json, ARGS_TYPE);
        } catch (Exception e) {
            log.warn("Failed to parse tool arguments JSON: {}", e.toString());
            return Map.of();
        }
    }
}
