package com.barnabas.aimodeling.chat;

public record ChatResult(boolean ok, String text, ChatErrorKind kind, String userMessage, String techDetail) {

    public static ChatResult ok(String text) {
        return new ChatResult(true, text, null, null, null);
    }

    public static ChatResult fail(ChatErrorKind kind, String techDetail) {
        return new ChatResult(false, null, kind, kind.userMessage(), techDetail);
    }

    public boolean isOk() {
        return ok;
    }
}
