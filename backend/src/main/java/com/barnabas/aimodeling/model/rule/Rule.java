package com.barnabas.aimodeling.model.rule;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;
import java.util.Map;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record Rule(
        String id,
        List<String> nodes,
        Map<String, List<Connection>> connections,
        Boolean disabled,
        List<NodeDetail> nodeDetails
) {
}
