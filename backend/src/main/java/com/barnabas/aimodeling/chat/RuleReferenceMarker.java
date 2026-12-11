package com.barnabas.aimodeling.chat;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class RuleReferenceMarker {

    public static final String PREFIX = "⟦RULE:";

    private static final Pattern PATTERN = Pattern.compile("⟦RULE:([^⟧]+)⟧");
    private static final Pattern OWN_LINE = Pattern.compile("(?m)^[ \\t]*⟦RULE:[^⟧]+⟧[ \\t]*\\r?\\n?");

    private RuleReferenceMarker() {}

    public static Set<String> extractExpressions(String text) {
        Set<String> expressions = new LinkedHashSet<>();
        if (text == null) return expressions;
        Matcher m = PATTERN.matcher(text);
        while (m.find()) {
            expressions.add(m.group(1));
        }
        return expressions;
    }

    public static String strip(String text) {
        if (text == null) return null;
        String withoutLines = OWN_LINE.matcher(text).replaceAll("");
        return PATTERN.matcher(withoutLines).replaceAll("");
    }
}
