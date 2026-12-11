package com.barnabas.aimodeling.model.changelog.api;

import com.fasterxml.jackson.annotation.JsonValue;

public enum ChangeRowStatus {
    ADDED("added"),
    REMOVED("removed"),
    CHANGED("changed"),
    UNCHANGED("unchanged"),
    MANUAL("manual");

    private final String wireValue;

    ChangeRowStatus(String wireValue) {
        this.wireValue = wireValue;
    }

    @JsonValue
    public String wireValue() {
        return wireValue;
    }
}
