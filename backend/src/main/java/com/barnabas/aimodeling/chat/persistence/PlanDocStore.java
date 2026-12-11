package com.barnabas.aimodeling.chat.persistence;

public interface PlanDocStore {

    String getPlan(String workspaceId);

    void savePlan(String workspaceId, String content);

    void clearPlan(String workspaceId);
}
