package com.barnabas.aimodeling.platform.sse;

import java.util.Map;

public record ProgressEvent(String type, String message, Map<String, Object> data, long timestamp) {

    public static ProgressEvent of(String type, String message) {
        return new ProgressEvent(type, message, Map.of(), System.currentTimeMillis());
    }

    public static ProgressEvent of(String type, String message, Map<String, Object> data) {
        return new ProgressEvent(type, message, data == null ? Map.of() : data, System.currentTimeMillis());
    }
}
