package com.barnabas.aimodeling.model.localization;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.Map;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record LocalizationChange(
        String id,
        String localizationType,
        Map<String, String> values,
        Boolean rtf,
        String fallback
) {
}
