package com.barnabas.aimodeling.chat.cancel;

import com.barnabas.aimodeling.platform.merlin.context.MerlinContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.concurrent.ConcurrentHashMap;

@Component
public class TurnRegistry {

    private static final Logger log = LoggerFactory.getLogger(TurnRegistry.class);

    private final ConcurrentHashMap<String, MerlinContext> activeTurns = new ConcurrentHashMap<>();

    public void begin(String workspaceId, MerlinContext context) {
        MerlinContext previous = activeTurns.put(workspaceId, context);
        if (previous != null) {
            log.warn(
                    "A new turn started for workspace {} while one was still active; cancelling the previous turn",
                    workspaceId);
            previous.requestCancel();
        }
    }

    public void end(String workspaceId, MerlinContext context) {
        activeTurns.remove(workspaceId, context);
    }

    public boolean isActive(String workspaceId) {
        return activeTurns.containsKey(workspaceId);
    }

    public boolean tryBegin(String workspaceId, MerlinContext context) {
        return activeTurns.putIfAbsent(workspaceId, context) == null;
    }

    public boolean requestStop(String workspaceId) {
        MerlinContext context = activeTurns.get(workspaceId);
        if (context == null) {
            return false;
        }
        context.requestCancel();
        return true;
    }
}
