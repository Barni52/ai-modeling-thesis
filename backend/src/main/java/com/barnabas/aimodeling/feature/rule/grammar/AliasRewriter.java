package com.barnabas.aimodeling.feature.rule.grammar;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class AliasRewriter {

    private static final Pattern QUOTED_SPAN = Pattern.compile("\"[^\"]*\"");

    private static final Map<String, String> ALIASES = new LinkedHashMap<>();

    static {
        ALIASES.put("IMPLIES_AS_DEFAULT", ":->");
        ALIASES.put("IMPLIES", "->");
        ALIASES.put("CORRESPONDS", "<->");
        ALIASES.put("ACTIVATES", "#");
        ALIASES.put("NOT_WITH", "<!>");
        ALIASES.put("SET_MANDATORY", "makeMandatory");
        ALIASES.put("SETS_WRITE_PROTECTION", "readonly");
        ALIASES.put("SETS_INVISIBLE", "setInvisible");
        ALIASES.put("SET_AS_USER_INPUT", "setUserInput");
        ALIASES.put("ONLY_WITH", "onlyWith");
        ALIASES.put("REMOVES", "removes");

        ALIASES.put("AND_MERGER", "&merge");
        ALIASES.put("OR_MERGER", "|merge");
        ALIASES.put("XOR_MERGER", "^merge");
        ALIASES.put("AND_SPLITTER", "&split");
        ALIASES.put("OR_SPLITTER", "|split");
        ALIASES.put("XOR_SPLITTER", "^split");

        ALIASES.put("GREATER_THAN_OR_EQUAL", ">=");
        ALIASES.put("LESS_THAN_OR_EQUAL", "<=");
        ALIASES.put("GREATER_THAN", ">");
        ALIASES.put("LESS_THAN", "<");
        ALIASES.put("NOT_EQUAL", "!=");
        ALIASES.put("EQUAL", "=");

        ALIASES.put("ROUND_UP", "ceil");
        ALIASES.put("ROUND_DOWN", "floor");
        ALIASES.put("DIVISION", "/");
        ALIASES.put("CONCAT", "concat");
        ALIASES.put("SQUARE", "**");
        ALIASES.put("SQRT", "sqrt");
        ALIASES.put("SUM", "+");
        ALIASES.put("SUB", "-");
        ALIASES.put("MUL", "*");
    }

    private AliasRewriter() {}

    public static String rewrite(String expression) {
        Matcher quoted = QUOTED_SPAN.matcher(expression);
        StringBuilder out = new StringBuilder();
        int lastEnd = 0;
        while (quoted.find()) {
            out.append(rewriteUnquoted(expression.substring(lastEnd, quoted.start())));
            out.append(expression, quoted.start(), quoted.end());
            lastEnd = quoted.end();
        }
        out.append(rewriteUnquoted(expression.substring(lastEnd)));
        return out.toString();
    }

    private static String rewriteUnquoted(String segment) {
        String result = segment;
        for (Map.Entry<String, String> entry : ALIASES.entrySet()) {
            result = result.replaceAll("\\b" + entry.getKey() + "\\b", entry.getValue());
        }
        return result;
    }
}
