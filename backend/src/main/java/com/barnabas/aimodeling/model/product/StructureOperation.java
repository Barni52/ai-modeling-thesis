package com.barnabas.aimodeling.model.product;

import com.barnabas.aimodeling.model.file.FileRestriction;
import com.fasterxml.jackson.annotation.JsonProperty;

public record StructureOperation(
        StructureOpType op,
        @JsonProperty(required = false) String name,
        @JsonProperty(required = false) String parent,
        @JsonProperty(required = false) Boolean mandatory,
        @JsonProperty(required = false) Boolean multiSelect,
        @JsonProperty(required = false) VariableType variableType,
        @JsonProperty(required = false) QuantityType quantityType,
        @JsonProperty(required = false) String element,
        @JsonProperty(required = false) Double min,
        @JsonProperty(required = false) Double max,
        @JsonProperty(required = false) Double defaultNumber,
        @JsonProperty(required = false) NumberUnit unit,
        @JsonProperty(required = false) String customUnit,
        @JsonProperty(required = false) Integer precision,
        @JsonProperty(required = false) Integer minLength,
        @JsonProperty(required = false) Integer maxLength,
        @JsonProperty(required = false) String pattern,
        @JsonProperty(required = false) String defaultText,
        @JsonProperty(required = false) Boolean allowMultiple,
        @JsonProperty(required = false) FileRestriction fileRestriction,
        @JsonProperty(required = false) Boolean computed
) {
}
