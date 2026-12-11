package com.barnabas.aimodeling.model.changelog.api;

import com.fasterxml.jackson.annotation.JsonValue;

public enum FileChangeStatus {
    EXISTING("existing"),
    CREATED_IN_RANGE("createdInRange"),
    MOVED_IN_RANGE("movedInRange"),
    DELETED_IN_RANGE("deletedInRange");

    private final String wireValue;

    FileChangeStatus(String wireValue) {
        this.wireValue = wireValue;
    }

    @JsonValue
    public String wireValue() {
        return wireValue;
    }
}
