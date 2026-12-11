package com.barnabas.aimodeling.model.product;

public enum Cardinality {
    ZERO_STAR,
    ZERO_ONE,
    ONE_ONE,
    ONE_STAR;

    public static Cardinality of(boolean mandatory, boolean multiSelect) {
        if (mandatory && multiSelect) return ONE_STAR;
        if (mandatory)                return ONE_ONE;
        if (multiSelect)              return ZERO_STAR;
        return ZERO_ONE;
    }
}
