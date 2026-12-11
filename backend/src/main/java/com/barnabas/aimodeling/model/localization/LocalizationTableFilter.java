package com.barnabas.aimodeling.model.localization;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record LocalizationTableFilter(
        String text,
        String completeness,
        List<String> types,
        String invisibles
) {
}
