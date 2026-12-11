package com.barnabas.aimodeling.feature.changelog;

public class RevertNotice {

    public static final String TOKEN = "⟦REVERTED⟧";

    public static String compose(int turnCount, String anchorSnippet) {
        String snippet = anchorSnippet == null || anchorSnippet.isBlank()
                ? "" : " starting at \"" + anchorSnippet + "\"";
        return TOKEN + "The user reverted the model to its state from before "
                + (turnCount == 1 ? "your last change" : "your last " + turnCount + " changes")
                + snippet + ". Every model change from those turns has been rolled back. "
                + "Do not assume any of it still exists - re-read the current state before making further edits.";
    }

    public static boolean isNotice(String text) {
        return text != null && text.startsWith(TOKEN);
    }

    public static String strip(String text) {
        return isNotice(text) ? text.substring(TOKEN.length()) : text;
    }
}
