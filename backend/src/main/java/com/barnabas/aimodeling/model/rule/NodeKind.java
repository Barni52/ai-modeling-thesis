package com.barnabas.aimodeling.model.rule;

public enum NodeKind {
    PRODUCT("RuletreeReferenceNode"),
    FEATURE("ConditionalStateNode");

    private final String nodeType;

    NodeKind(String nodeType) {
        this.nodeType = nodeType;
    }

    public String nodeType() {
        return nodeType;
    }
}
