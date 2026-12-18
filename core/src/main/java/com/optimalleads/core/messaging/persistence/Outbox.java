package com.optimalleads.core.messaging.persistence;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.optimalleads.core.application.port.EventOutbox;
import com.optimalleads.core.messaging.EventEnvelope;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Serializes events and stores them in the outbox using the existing transaction.
 * The event is committed or rolled back together with the business change.
 */
@Component
public class Outbox implements EventOutbox {
    private final OutboxRepository repository;
    private final ObjectMapper objectMapper;

    public Outbox(OutboxRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void add(EventEnvelope event) {
        try {
            repository.save(new OutboxEvent(event.eventId(), event.aggregateId(), objectMapper.writeValueAsString(event)));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Cannot serialize outbox event", e);
        }
    }
}
