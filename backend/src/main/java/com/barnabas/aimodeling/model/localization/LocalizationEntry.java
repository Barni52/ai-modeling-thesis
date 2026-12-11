package com.barnabas.aimodeling.model.localization;

import java.util.Map;

public record LocalizationEntry(
        String id,
        String parent,
        String name,
        String elementType,
        boolean children,
        String locType,
        boolean rtf,
        boolean readOnly,
        Map<String, String> values,
        String fallback
) {
}
