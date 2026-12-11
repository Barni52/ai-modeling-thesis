package com.barnabas.aimodeling.chat.persistence;

import java.util.List;
import java.util.Optional;

public interface ChatPdfStore {

    void save(String workspaceId, int userMsgOrdinal,
              String filename, String contentType, byte[] data);

    List<PdfAttachmentMeta> listMetaByWorkspace(String workspaceId);

    Optional<byte[]> loadBytes(String workspaceId, String filename);

    void deleteByWorkspace(String workspaceId);
}
