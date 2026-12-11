package com.barnabas.aimodeling.model.rule;

import com.fasterxml.jackson.annotation.JsonInclude;

public record RuleInsert(
        @JsonInclude(JsonInclude.Include.NON_NULL)
        String afterRule,
        Rule rule
) {
}
