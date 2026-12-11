package com.barnabas.aimodeling.model.structuralrule;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ConsistsOfCardinality(
        boolean addSubProductsSeparately,
        Integer minValue,
        Integer maxValue,
        Integer defaultValue,
        String minVariable,
        String maxVariable,
        String defaultVariable
) {
}
