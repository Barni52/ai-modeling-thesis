package com.barnabas.aimodeling.feature.rule.grammar;

import org.antlr.v4.runtime.BaseErrorListener;
import org.antlr.v4.runtime.Parser;
import org.antlr.v4.runtime.ParserRuleContext;
import org.antlr.v4.runtime.RecognitionException;
import org.antlr.v4.runtime.Recognizer;
import org.antlr.v4.runtime.Token;

public class ThrowingErrorListener extends BaseErrorListener {

    private static final String COMPARISON_LEFT_HINT =
            " Hint: the LEFT side of a comparison must be a bare variable, literal, or offer param — arithmetic is"
                    + " not allowed there. Put the arithmetic on the RIGHT side of the comparison (flip the operator"
                    + " if needed), or set it into a computed variable and compare against that variable.";

    private final String source;

    public ThrowingErrorListener(String source) {
        this.source = source;
    }

    @Override
    public void syntaxError(Recognizer<?, ?> recognizer,
                            Object offendingSymbol,
                            int line,
                            int charPositionInLine,
                            String msg,
                            RecognitionException e) {
        String offendingText = (offendingSymbol instanceof Token t) ? "'" + t.getText() + "'" : "<unknown>";
        String expected = "";
        String hint = "";
        if (recognizer instanceof Parser parser) {
            try {
                expected = " Expected one of: " + parser.getExpectedTokens().toString(parser.getVocabulary());
            } catch (RuntimeException ignored) {
            }
            if (offendingSymbol instanceof Token t && "(".equals(t.getText()) && insideNumericCompare(parser)) {
                hint = COMPARISON_LEFT_HINT;
            }
        }
        String full = "Bad rule expression at line " + line + ":" + charPositionInLine
                + " — unexpected " + offendingText + "." + expected
                + hint
                + " ANTLR: " + msg + ". Full input: " + source;
        throw new RuleExpressionException(full, e);
    }

    private static boolean insideNumericCompare(Parser parser) {
        for (ParserRuleContext ctx = parser.getContext(); ctx != null; ctx = ctx.getParent()) {
            if (ctx instanceof RuntimeParser.NumericCompareContext) {
                return true;
            }
        }
        return false;
    }
}
