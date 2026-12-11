package com.barnabas.aimodeling.model.rule;

import com.fasterxml.jackson.annotation.JsonProperty;

public record RuleBoxAddition(
        Integer firstRule,
        Integer lastRule,
        @JsonProperty(required = false) String caption,
        @JsonProperty(required = false) BoxColor color) {
}
