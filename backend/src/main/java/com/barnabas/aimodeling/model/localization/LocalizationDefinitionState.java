package com.barnabas.aimodeling.model.localization;

import java.util.List;

public record LocalizationDefinitionState(
        List<LocalizationFileRef> selectedFiles,
        List<String> selectedLocales,
        List<String> selectedTypes
) {
}
