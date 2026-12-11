package com.barnabas.aimodeling.chat;

public enum ChatErrorKind {

    RATE_LIMITED("The AI is busy right now — please try again in a moment.", true),
    MODEL_UNAVAILABLE("The AI service is temporarily unavailable. Please try again shortly.", true),
    AUTH("The AI is misconfigured. Please contact support.", false),
    BAD_REQUEST("The AI couldn't process this request.", false),
    TOOL_ERROR("A tool failed during the request.", true),
    UNKNOWN("Something went wrong while talking to the AI.", true);

    private final String userMessage;
    private final boolean retryable;

    ChatErrorKind(String userMessage, boolean retryable) {
        this.userMessage = userMessage;
        this.retryable = retryable;
    }

    public String userMessage() {
        return userMessage;
    }

    public boolean retryable() {
        return retryable;
    }
}
