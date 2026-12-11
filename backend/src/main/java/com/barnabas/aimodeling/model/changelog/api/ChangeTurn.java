package com.barnabas.aimodeling.model.changelog.api;

import com.barnabas.aimodeling.model.changelog.ChangeTurnStatus;

import java.util.List;

public record ChangeTurn(
        String id,
        String promptSnippet,
        long startedAt,
        ChangeTurnStatus status,
        boolean acknowledged,
        boolean revertible,
        String barrierReason,
        List<String> files,
        boolean infoOnly
) {
}
