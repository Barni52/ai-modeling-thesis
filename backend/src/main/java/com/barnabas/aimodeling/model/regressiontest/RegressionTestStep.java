package com.barnabas.aimodeling.model.regressiontest;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record RegressionTestStep(
        String caption,
        String stepId,
        String result,
        String type,
        Double duration,
        String details,
        List<RegressionTestStep> steps
) {
}
