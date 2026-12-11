package com.barnabas.aimodeling.model.changelog.api;

import java.util.List;

public record RevertResult(
        RevertOutcome outcome,
        List<RevertFailure> failures,
        List<ChangeTurn> turns
) {
}
