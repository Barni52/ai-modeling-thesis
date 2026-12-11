package com.barnabas.aimodeling.model.changelog.api;

import java.util.List;

public record ChangeMarkersFileEntry(
        String filePath,
        List<String> elementIds,
        List<String> ruleIds
) {
}
