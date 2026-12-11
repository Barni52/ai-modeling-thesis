package com.barnabas.aimodeling.model.product;

public enum QuantityType {
    INTEGER(VariableType.INTEGER),
    FLOAT(VariableType.FLOAT),
    CURRENCY(VariableType.CURRENCY);

    private final VariableType variableType;

    QuantityType(VariableType variableType) {
        this.variableType = variableType;
    }

    public VariableType variableType() {
        return variableType;
    }
}
