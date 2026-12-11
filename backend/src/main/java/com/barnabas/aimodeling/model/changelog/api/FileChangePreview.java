package com.barnabas.aimodeling.model.changelog.api;

import java.util.List;

public record FileChangePreview(
        String filePath,
        FileChangeStatus fileStatus,
        String originalPath,
        boolean manualDrift,
        List<StructureRow> structure,
        List<RulePreview> rules,
        List<StructuralRulePreview> structuralRules
) {
}
