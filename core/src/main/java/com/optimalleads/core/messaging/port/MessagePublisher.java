package com.optimalleads.core.messaging.port;

/** Publishes a serialized message without coupling the dispatcher to a broker. */
public interface MessagePublisher {
    void publish(String key, String body);
}
