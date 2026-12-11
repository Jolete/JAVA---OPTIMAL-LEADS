package com.optimalleads.saga.infrastructure.messaging.consumer;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.optimalleads.core.messaging.EventEnvelope;
import com.optimalleads.saga.application.service.SagaOrchestrator;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class SagaConsumers {
    private final ObjectMapper objectMapper;
    private final SagaOrchestrator orchestrator;
    public SagaConsumers(ObjectMapper objectMapper, SagaOrchestrator orchestrator) {
        this.objectMapper = objectMapper;
        this.orchestrator = orchestrator;
    }

    @KafkaListener(topics = "${optimalleads.chat.topic}", groupId = "${optimalleads.chat.group}")
    public void chat(String body) { handle(body); }

    @RabbitListener(queues = "${optimalleads.leads.queue}")
    public void leads(String body) { handle(body); }

    private void handle(String body) {
        try {
            orchestrator.handle(objectMapper.readValue(body, EventEnvelope.class));
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("Invalid event JSON", e);
        }
    }
}
