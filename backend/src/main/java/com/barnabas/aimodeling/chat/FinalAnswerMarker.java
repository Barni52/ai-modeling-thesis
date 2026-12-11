package com.barnabas.aimodeling.chat;

public final class FinalAnswerMarker {

    public static final String TOKEN = "⟦ANSWER⟧";

    private FinalAnswerMarker() {}

    public static String strip(String text) {
        if (text == null) return null;
        int idx = text.indexOf(TOKEN);
        if (idx < 0) return text;
        return text.substring(idx + TOKEN.length()).stripLeading();
    }
}
