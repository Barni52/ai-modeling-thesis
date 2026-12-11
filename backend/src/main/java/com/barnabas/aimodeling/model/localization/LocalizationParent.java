package com.barnabas.aimodeling.model.localization;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record LocalizationParent(String id, boolean recursive) {
}
