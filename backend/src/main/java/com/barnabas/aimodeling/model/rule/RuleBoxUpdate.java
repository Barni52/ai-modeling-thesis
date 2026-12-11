package com.barnabas.aimodeling.model.rule;

import com.fasterxml.jackson.annotation.JsonProperty;

public record RuleBoxUpdate(
        int box,
        @JsonProperty(required = false) Integer firstRule,
        @JsonProperty(required = false) Integer lastRule,
        @JsonProperty(required = false) String caption,
        @JsonProperty(required = false) BoxColor color) {
}
