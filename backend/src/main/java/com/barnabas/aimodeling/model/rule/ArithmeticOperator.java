package com.barnabas.aimodeling.model.rule;

public enum ArithmeticOperator {
    SUM("SumOperatorNode"),
    MUL("MulOperatorNode"),
    SUB("SubOperatorNode"),
    DIVISION("DivisionOperatorNode"),
    SQRT("SqrtOperatorNode"),
    SQUARE("SquareOperatorNode"),
    ROUND_UP("RoundUpOperatorNode"),
    ROUND_DOWN("RoundDownOperatorNode"),
    CONCAT("ConcatOperatorNode");

    private final String nodeType;

    ArithmeticOperator(String nodeType) {
        this.nodeType = nodeType;
    }

    public String nodeType() {
        return nodeType;
    }
}
