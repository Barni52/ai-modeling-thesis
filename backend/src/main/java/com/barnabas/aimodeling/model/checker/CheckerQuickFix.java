package com.barnabas.aimodeling.model.checker;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.Map;

@JsonIgnoreProperties(ignoreUnknown = true)
public record CheckerQuickFix(
        String type,
        String name,
        String description,
        Map<String, String> data
) {
}
