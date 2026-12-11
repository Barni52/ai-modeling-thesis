package com.barnabas.aimodeling.chat;

import dev.langchain4j.service.MemoryId;
import dev.langchain4j.service.TokenStream;
import dev.langchain4j.service.UserMessage;

public interface StreamingAssistant {

    TokenStream chat(
            @MemoryId String projectId,
            @UserMessage String userMessage
    );
}
