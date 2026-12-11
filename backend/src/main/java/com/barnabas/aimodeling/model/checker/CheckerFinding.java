package com.barnabas.aimodeling.model.checker;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;
import java.util.Map;

@JsonIgnoreProperties(ignoreUnknown = true)
public record CheckerFinding(
        String severity,
        String translatedMessage,
        List<CheckerQuickFix> quickfixes,
        List<ResourceReference> resourceReferences,
        Map<String, String> parameters
) {
}
