package com.barnabas.aimodeling.model.changelog.journal;

public record SnapshotRow(
        String turnId,
        String filePath,
        String kind,
        String domain,
        String payloadJson
) {
}
