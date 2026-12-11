package com.barnabas.aimodeling.model.localization;

import java.util.List;

public record LocalizationTableResponse(
        List<LocalizationEntry> entries,
        List<String> locales,
        String sourceLocale
) {
}
