package com.barnabas.aimodeling.chat.cancel;

public class TurnCancelledException extends RuntimeException {

    public TurnCancelledException(String workspaceId) {
        super("AI turn cancelled for workspace " + workspaceId);
    }
}
