package com.barnabas.aimodeling.model.config;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

public record TenantConfigLocalesResponse(
        List<String> countries,
        @JsonProperty("lanuages") List<String> languages
) {
}
