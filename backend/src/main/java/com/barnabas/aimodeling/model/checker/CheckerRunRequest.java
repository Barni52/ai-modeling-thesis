package com.barnabas.aimodeling.model.checker;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record CheckerRunRequest(String locale) {
}
