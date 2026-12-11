package com.barnabas.aimodeling.model.changelog.journal;

public record ChangeRow(
        String turnId,
        int seq,
        String tool,
        String filePath,
        String summaryJson,
        String status
) {
}
