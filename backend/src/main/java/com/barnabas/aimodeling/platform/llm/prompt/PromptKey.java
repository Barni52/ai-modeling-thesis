package com.barnabas.aimodeling.platform.llm.prompt;

public enum PromptKey {

    BASIC_CHAT("chatbot/chatbot-prompt-basic"),
    CHAT_MECHANICS("chatbot/chatbot-chat-mechanics"),
    MODELING_DOCTRINE("shared/modeling-doctrine"),
    RULE_GRAMMAR("shared/rule-grammar"),
    MCP_PREAMBLE("mcp/mcp-preamble");

    private final String key;

    PromptKey(String key) {
        this.key = key;
    }

    public String key() {
        return key;
    }
}
