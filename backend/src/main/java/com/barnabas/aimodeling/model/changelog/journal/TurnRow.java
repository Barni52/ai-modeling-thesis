package com.barnabas.aimodeling.model.changelog.journal;

import com.barnabas.aimodeling.model.changelog.ChangeTurnStatus;

public record TurnRow(
        String id,
        String workspaceId,
        String promptSnippet,
        long startedAt,
        ChangeTurnStatus status,
        boolean acknowledged,
        String barrierReason
) {
}
