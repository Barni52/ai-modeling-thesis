package com.barnabas.aimodeling.platform.merlin.context;

import com.barnabas.aimodeling.model.file.EntityType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class MerlinContext {

    private static final Logger log = LoggerFactory.getLogger(MerlinContext.class);

    private final String workspaceId;
    private volatile String token;
    private volatile String tokenSourceWorkspaceId;
    private volatile String editingId;
    private volatile String tabId;
    private volatile EntityType entityType = EntityType.PRODUCT;
    private volatile boolean cancelled = false;
    private final Object cancelLock = new Object();
    private List<Runnable> cancelListeners = new ArrayList<>();
    private final Map<String, Integer> configCheckFailures = new ConcurrentHashMap<>();
    private final Map<String, String> lastConfigCheckReason = new ConcurrentHashMap<>();

    public MerlinContext(String workspaceId, String token) {
        this.workspaceId = workspaceId;
        this.token = token;
        this.tokenSourceWorkspaceId = workspaceId;
    }

    public String getWorkspaceId() {
        return workspaceId;
    }

    public String getToken() {
        return token;
    }

    public void setToken(String token) {
        this.token = token;
    }

    public String getTokenSourceWorkspaceId() {
        return tokenSourceWorkspaceId;
    }

    public void setTokenSourceWorkspaceId(String tokenSourceWorkspaceId) {
        this.tokenSourceWorkspaceId = tokenSourceWorkspaceId;
    }

    public String getEditingId() {
        return editingId;
    }

    public void setEditingId(String editingId) {
        this.editingId = editingId;
    }

    public String getTabId() {
        return tabId;
    }

    public void setTabId(String tabId) {
        this.tabId = tabId;
    }

    public EntityType getEntityType() {
        return entityType;
    }

    public void setEntityType(EntityType entityType) {
        this.entityType = entityType;
    }

    public String entityUrlSegment() {
        return entityType.urlSegment();
    }

    public void requestCancel() {
        List<Runnable> toRun;
        synchronized (cancelLock) {
            if (cancelled) {
                return;
            }
            cancelled = true;
            toRun = cancelListeners;
            cancelListeners = List.of();
        }
        toRun.forEach(this::runQuietly);
    }

    public void addCancelListener(Runnable listener) {
        synchronized (cancelLock) {
            if (!cancelled) {
                cancelListeners.add(listener);
                return;
            }
        }
        runQuietly(listener);
    }

    private void runQuietly(Runnable listener) {
        try {
            listener.run();
        } catch (RuntimeException e) {
            log.warn("Cancel listener failed for workspace {}: {}", workspaceId, e.toString());
        }
    }

    public boolean isCancelled() {
        return cancelled;
    }

    public int recordConfigCheckFailure(String productKey, String reason) {
        String normalized = reason == null ? "" : reason;
        String previous = lastConfigCheckReason.put(productKey, normalized);
        int increment = normalized.equals(previous) ? 2 : 1;
        return configCheckFailures.merge(productKey, increment, Integer::sum);
    }

    public int configCheckFailureCount(String productKey) {
        return configCheckFailures.getOrDefault(productKey, 0);
    }

    public String lastConfigCheckReasonFor(String productKey) {
        return lastConfigCheckReason.getOrDefault(productKey, "");
    }

    public void resetConfigCheck(String productKey) {
        configCheckFailures.remove(productKey);
        lastConfigCheckReason.remove(productKey);
    }
}
