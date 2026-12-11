package com.barnabas.aimodeling.model.rule;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record NodeDetail(
        String id,
        String type,
        String refId,
        String derivationState,
        Boolean negated,
        String optionState,
        String direction,
        String minuendId,
        String subtrahendId,
        String dividendId,
        String divisorId,
        List<String> connectionSequence,
        String mode,
        String value,
        String valueType,
        String triggerCondition,
        String overwriteMode,
        Double neutralElement
) {
}
