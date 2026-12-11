package com.barnabas.aimodeling.model.regressiontest;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AsyncJobStatusResponse(
        String status,
        Integer completedSteps,
        Integer totalSteps
) {
}
