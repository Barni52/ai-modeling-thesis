package com.barnabas.aimodeling.model.changelog.api;

import com.barnabas.aimodeling.model.rule.RenderedRule;

public record RulePreview(
        String id,
        ChangeRowStatus status,
        String gloss,
        RenderedRule rendered,
        RenderedRule renderedBefore
) {
}
