package com.barnabas.aimodeling.model.checker;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record CheckerJobResponse(
        String jobId,
        String state,
        List<CheckerFinding> checkerResults
) {
}
