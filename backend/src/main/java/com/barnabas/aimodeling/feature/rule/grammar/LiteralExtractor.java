package com.barnabas.aimodeling.feature.rule.grammar;

import com.barnabas.aimodeling.model.rule.ConstantValueType;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class LiteralExtractor {

    // <quoted_or_unquoted_value:TYPE>
    // - Quoted: "..." (no escape support; raw chars between double-quotes, no embedded ")
    // - Unquoted: any chars except " < > : whitespace
    // - Type: one uppercase ConstantValueType name
    private static final Pattern LITERAL_PATTERN = Pattern.compile(
            "<(?:\"([^\"]*)\"|([^\"<>:\\s]+)):([A-Z]+)>"
    );

    private LiteralExtractor() {}

    public record Result(String rewritten, Map<String, LiteralValue> literals) {}

    public static Result extract(String expression) {
        Matcher m = LITERAL_PATTERN.matcher(expression);
        Map<String, LiteralValue> literals = new LinkedHashMap<>();
        StringBuilder rewritten = new StringBuilder();
        int counter = 0;
        int lastEnd = 0;
        while (m.find()) {
            rewritten.append(expression, lastEnd, m.start());
            String quoted = m.group(1);
            String unquoted = m.group(2);
            String value = quoted != null ? quoted : unquoted;
            String typeStr = m.group(3);
            ConstantValueType type;
            try {
                type = ConstantValueType.valueOf(typeStr);
            } catch (IllegalArgumentException e) {
                throw new RuleExpressionException(
                        "Unknown literal type '" + typeStr + "' in '" + m.group() + "'. Valid types: "
                                + Arrays.toString(ConstantValueType.values()));
            }
            String placeholder = "const_lit" + counter + "_";
            literals.put(placeholder, new LiteralValue(value, type));
            rewritten.append(placeholder);
            counter++;
            lastEnd = m.end();
        }
        rewritten.append(expression, lastEnd, expression.length());
        return new Result(rewritten.toString(), literals);
    }

    public static String format(String value, ConstantValueType type) {
        if (type == ConstantValueType.STRING) {
            return "<\"" + value + "\":" + type.name() + ">";
        }
        return "<" + value + ":" + type.name() + ">";
    }
}
