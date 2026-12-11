package com.barnabas.aimodeling.model.checker;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record CheckerStartResponse(String jobId) {
}
