package com.barnabas.aimodeling.model.changelog.api;

import com.fasterxml.jackson.annotation.JsonValue;

public enum RevertOutcome {
    REVERTED("reverted"),
    FAILED("failed");

    private final String wireValue;

    RevertOutcome(String wireValue) {
        this.wireValue = wireValue;
    }

    @JsonValue
    public String wireValue() {
        return wireValue;
    }
}
