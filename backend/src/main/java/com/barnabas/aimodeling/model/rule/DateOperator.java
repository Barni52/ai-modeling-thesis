package com.barnabas.aimodeling.model.rule;

public enum DateOperator {
    ADD("AddDateTimeOperatorNode"),
    DIFF("DiffDateTimeOperatorNode"),
    EXTRACT("ExtractDateTimeOperatorNode"),
    ASSIGN("AssignDateTimeOperatorNode");

    private final String nodeType;

    DateOperator(String nodeType) {
        this.nodeType = nodeType;
    }

    public String nodeType() {
        return nodeType;
    }
}
