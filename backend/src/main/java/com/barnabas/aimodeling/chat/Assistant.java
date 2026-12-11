package com.barnabas.aimodeling.chat;

import dev.langchain4j.service.MemoryId;
import dev.langchain4j.service.UserMessage;

public interface Assistant {

    String chat(
            @MemoryId String projectId,
            @UserMessage String userMessage
    );
}
