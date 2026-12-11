package com.barnabas.aimodeling.model.regressiontest;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AsyncJobStartResponse(
        String jobId,
        String pollingUrl,
        String resultUrl,
        String resultExpiresAfter
) {
}
