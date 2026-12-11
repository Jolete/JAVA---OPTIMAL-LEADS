package com.optimalleads.core.messaging;

public interface MessagePublisher {
    void publish(String key, String body);
}
