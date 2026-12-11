package com.barnabas.aimodeling.model.changelog.api;

import com.barnabas.aimodeling.model.structuralrule.StructuralRuleType;

public record StructuralRulePreview(
        StructuralRuleType type,
        String relatedName,
        ChangeRowStatus status,
        String detail
) {
}
