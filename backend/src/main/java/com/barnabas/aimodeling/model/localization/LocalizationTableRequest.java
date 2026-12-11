package com.barnabas.aimodeling.model.localization;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record LocalizationTableRequest(
        String locale,
        LocalizationTableFilter filter,
        List<LocalizationParent> parents
) {
}
