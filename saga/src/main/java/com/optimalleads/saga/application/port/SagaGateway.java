package com.optimalleads.saga.application.port;

import com.optimalleads.core.messaging.EventEnvelope;

public interface SagaGateway {
    void ingest(EventEnvelope event);
    void createLead(String conversationId, String title, String correlationId);
}
