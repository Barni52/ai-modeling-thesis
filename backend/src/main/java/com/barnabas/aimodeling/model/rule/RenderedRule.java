package com.barnabas.aimodeling.model.rule;

import java.util.Map;

public record RenderedRule(
        String markerId,
        Rule graph,
        String expression,
        String gloss,
        Map<String, ElementMeta> metadata
) {
}
