package com.barnabas.aimodeling.model.localization;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record LocalizationDefinitionUpdateRequest(
        List<LocalizationFileRef> availableFiles,
        List<String> availableLocales,
        List<LocalizationFileRef> selectedFiles,
        List<String> selectedLocales,
        List<String> selectedTypes
) {
}
