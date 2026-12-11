package com.barnabas.aimodeling.model.structuralrule;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ConsistsOfEntry(
        String consistsOfId,
        boolean automaticBuildOut,
        ConsistsOfCardinality cardinality,
        boolean ruleBased
) {
}
