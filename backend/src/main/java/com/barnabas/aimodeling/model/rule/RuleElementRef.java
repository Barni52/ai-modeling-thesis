package com.barnabas.aimodeling.model.rule;

public record RuleElementRef(String id, NodeKind kind, boolean isVariable, boolean isNumericVariable) {
}
