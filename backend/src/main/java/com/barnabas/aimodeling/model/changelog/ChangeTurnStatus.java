package com.barnabas.aimodeling.model.changelog;

import com.fasterxml.jackson.annotation.JsonValue;

import java.util.Locale;

public enum ChangeTurnStatus {
    TRACKED,
    BARRIER,
    REVERTED,
    REVERT_FAILED;

    @JsonValue
    public String dbValue() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static ChangeTurnStatus fromDbValue(String value) {
        return valueOf(value.toUpperCase(Locale.ROOT));
    }
}
