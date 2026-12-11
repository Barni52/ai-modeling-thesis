package com.barnabas.aimodeling.model.changelog.api;

import com.fasterxml.jackson.annotation.JsonValue;

public enum StructureRowKind {
    FEATURE("feature"),
    FOLDER("folder"),
    ATTRIBUTE("attribute"),
    VARIABLE("variable");

    private final String wireValue;

    StructureRowKind(String wireValue) {
        this.wireValue = wireValue;
    }

    @JsonValue
    public String wireValue() {
        return wireValue;
    }
}
