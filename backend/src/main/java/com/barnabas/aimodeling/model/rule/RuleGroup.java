package com.barnabas.aimodeling.model.rule;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record RuleGroup(
        String id,
        String caption,
        String color,
        String firstContainedRule,
        String lastContainedRule
) {
}
