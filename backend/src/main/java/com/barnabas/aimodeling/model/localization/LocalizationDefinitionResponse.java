package com.barnabas.aimodeling.model.localization;

import java.util.List;

public record LocalizationDefinitionResponse(
        List<String> availableLocales,
        List<String> availableTypes,
        LocalizationDefinitionState state
) {
}
