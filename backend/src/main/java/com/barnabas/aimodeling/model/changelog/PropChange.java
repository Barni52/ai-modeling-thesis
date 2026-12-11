package com.barnabas.aimodeling.model.changelog;

public record PropChange(
        String property,
        Object before,
        Object after
) {
}
