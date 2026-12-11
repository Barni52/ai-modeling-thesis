package com.barnabas.aimodeling.platform.sse;

public interface ProgressPublisher {

    void publish(String channelId, ProgressEvent event);

    void complete(String channelId);

    void error(String channelId, Throwable t);

    default void publish(String channelId, String type, String message) {
        publish(channelId, ProgressEvent.of(type, message));
    }
}
