package com.barnabas.aimodeling.model.checker;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.Map;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ResourceReference(
        String checker,
        String detail,
        String fileExtension,
        String location,
        Map<String, String> params,
        String remote
) {
}
