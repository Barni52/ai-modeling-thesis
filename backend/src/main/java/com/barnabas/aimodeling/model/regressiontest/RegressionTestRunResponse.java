package com.barnabas.aimodeling.model.regressiontest;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record RegressionTestRunResponse(List<RegressionTestResult> tests) {
}
