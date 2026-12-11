package com.barnabas.aimodeling.chat.persistence;

public record PdfAttachmentMeta(
        long id,
        String workspaceId,
        int userMsgOrdinal,
        String filename,
        String contentType,
        long size,
        long createdAt) {
}
