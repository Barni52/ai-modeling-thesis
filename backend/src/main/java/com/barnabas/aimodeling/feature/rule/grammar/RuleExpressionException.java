package com.barnabas.aimodeling.feature.rule.grammar;

public class RuleExpressionException extends RuntimeException {
    public RuleExpressionException(String message) {
        super(message);
    }

    public RuleExpressionException(String message, Throwable cause) {
        super(message, cause);
    }
}
