package com.optimalleads.core.application.port;

import com.optimalleads.core.messaging.EventEnvelope;

public interface EventOutbox {
    void add(EventEnvelope event);
}
