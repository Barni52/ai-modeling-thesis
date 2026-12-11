package com.barnabas.aimodeling.model.product;

public enum VariableType {
    TEXT("ProductStructureTextVariable"),
    INTEGER("ProductStructureIntVariable"),
    FLOAT("ProductStructureFloatVariable"),
    CURRENCY("ProductStructureCurrencyVariable"),
    DATE("ProductStructureDateVariable"),
    FILE("ProductStructureFileVariable");

    private final String apiType;

    VariableType(String apiType) {
        this.apiType = apiType;
    }

    public String apiType() {
        return apiType;
    }
}
