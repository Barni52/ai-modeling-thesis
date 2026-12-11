package com.barnabas.aimodeling.chat;

public enum ChatMode {
    READ,
    PLAN,
    AGENT;

    public static ChatMode fromIdSafe(String id) {
        if (id == null) {
            return READ;
        }
        String trimmed = id.trim().toLowerCase();
        if (trimmed.equals("agent")) {
            return AGENT;
        }
        if (trimmed.equals("plan")) {
            return PLAN;
        }
        return READ;
    }
}
