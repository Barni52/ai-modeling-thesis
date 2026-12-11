package com.barnabas.aimodeling.chat;

import com.barnabas.aimodeling.model.rule.RenderedRule;

import java.util.List;

public class ChatMessage {
    private String content;
    private long time;
    private String senderType;
    private List<String> fileNames;
    private boolean error;
    private String errorCode;
    private boolean retryable;
    private boolean rolledBack;
    private List<RenderedRule> referencedRules;

    public ChatMessage() {
    }

    public static ChatMessage ofServer(String content) {
        ChatMessage m = new ChatMessage();
        m.content = content;
        m.senderType = "server";
        m.time = System.currentTimeMillis();
        return m;
    }

    public static ChatMessage ofError(String userMessage, String errorCode, boolean retryable) {
        ChatMessage m = new ChatMessage();
        m.content = userMessage;
        m.senderType = "server";
        m.time = System.currentTimeMillis();
        m.error = true;
        m.errorCode = errorCode;
        m.retryable = retryable;
        return m;
    }

    public static ChatMessage ofRolledBack() {
        ChatMessage m = new ChatMessage();
        m.senderType = "server";
        m.time = System.currentTimeMillis();
        m.rolledBack = true;
        return m;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public long getTime() {
        return time;
    }

    public void setTime(long time) {
        this.time = time;
    }

    public String getSenderType() {
        return senderType;
    }

    public void setSenderType(String senderType) {
        this.senderType = senderType;
    }

    public List<String> getFileNames() {
        return fileNames;
    }

    public void setFileNames(List<String> fileNames) {
        this.fileNames = fileNames;
    }

    public boolean isError() {
        return error;
    }

    public void setError(boolean error) {
        this.error = error;
    }

    public String getErrorCode() {
        return errorCode;
    }

    public void setErrorCode(String errorCode) {
        this.errorCode = errorCode;
    }

    public boolean isRetryable() {
        return retryable;
    }

    public void setRetryable(boolean retryable) {
        this.retryable = retryable;
    }

    public boolean isRolledBack() {
        return rolledBack;
    }

    public void setRolledBack(boolean rolledBack) {
        this.rolledBack = rolledBack;
    }

    public List<RenderedRule> getReferencedRules() {
        return referencedRules;
    }

    public void setReferencedRules(List<RenderedRule> referencedRules) {
        this.referencedRules = referencedRules;
    }
}
