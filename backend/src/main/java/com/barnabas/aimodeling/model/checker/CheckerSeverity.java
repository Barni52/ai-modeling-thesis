package com.barnabas.aimodeling.model.checker;

public enum CheckerSeverity {
    CRASH(0),
    ERROR(1),
    WARNING(2),
    DEPRECATION(3),
    INFO(4),
    UNKNOWN(5);

    private final int order;

    CheckerSeverity(int order) {
        this.order = order;
    }

    public int order() {
        return order;
    }

    public boolean isBlocking() {
        return this == CRASH || this == ERROR;
    }

    public static CheckerSeverity fromWire(String severity) {
        if (severity == null) return UNKNOWN;
        try {
            return valueOf(severity.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return UNKNOWN;
        }
    }
}
