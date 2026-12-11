package com.barnabas.aimodeling.feature.changelog;

public class PreviewConflictException extends RuntimeException {

    private final String reason;
    private final String blockingTurnId;

    public PreviewConflictException(String reason, String blockingTurnId) {
        super(reason);
        this.reason = reason;
        this.blockingTurnId = blockingTurnId;
    }

    public String reason() {
        return reason;
    }

    public String blockingTurnId() {
        return blockingTurnId;
    }
}
