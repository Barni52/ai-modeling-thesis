package com.barnabas.aimodeling.model.changelog.api;

import java.util.List;

public record ChangesPreview(
        String anchorTurnId,
        List<String> coveredTurnIds,
        boolean revertible,
        String blockedReason,
        List<FileChangePreview> files,
        List<TurnSideEffect> notCovered
) {
}
