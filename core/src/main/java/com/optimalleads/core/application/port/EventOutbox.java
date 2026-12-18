package com.optimalleads.core.application.port;

import com.optimalleads.core.messaging.EventEnvelope;

/**
 * Records events for later publication, without exposing how they are stored.
 * Delivery can be retried, so consumers must tolerate duplicate events.
 */
public interface EventOutbox {
    void add(EventEnvelope event);
}
