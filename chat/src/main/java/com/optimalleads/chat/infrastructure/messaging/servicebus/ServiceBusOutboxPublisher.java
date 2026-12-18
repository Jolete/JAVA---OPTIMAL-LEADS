package com.optimalleads.chat.infrastructure.messaging.servicebus;

import com.azure.messaging.servicebus.ServiceBusClientBuilder;
import com.azure.messaging.servicebus.ServiceBusMessage;
import com.azure.messaging.servicebus.ServiceBusSenderClient;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.optimalleads.core.messaging.port.MessagePublisher;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.stereotype.Component;
import org.springframework.util.Assert;

@Component
@ConditionalOnProperty(name = "optimalleads.messaging.provider", havingValue = "azure-service-bus")
public class ServiceBusOutboxPublisher implements MessagePublisher {
    private final ServiceBusSenderClient sender;
    private final ObjectMapper objectMapper;

    public ServiceBusOutboxPublisher(ServiceBusSenderClient sender, ObjectMapper objectMapper) {
        this.sender = sender;
        this.objectMapper = objectMapper;
    }

    @Override
    public void publish(String key, String body) {
        try {
            var event = objectMapper.readTree(body);
            Assert.isTrue(event != null && event.path("event_id").isTextual(), "Event ID must be a string");
            String eventId = event.path("event_id").asText();
            Assert.hasText(eventId, "Event ID must not be empty");
            sender.sendMessage(new ServiceBusMessage(body).setContentType("application/json").setMessageId(eventId));
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Cannot read Service Bus event ID", exception);
        }
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnProperty(name = "optimalleads.messaging.provider", havingValue = "azure-service-bus")
    static class SenderConfiguration {
        @Bean(destroyMethod = "close")
        ServiceBusSenderClient chatServiceBusSender(
                @Value("${optimalleads.messaging.service-bus.connection-string:}") String connectionString,
                @Value("${optimalleads.messaging.queue}") String queue) {
            Assert.hasText(connectionString, "Azure Service Bus connection string must not be empty");
            Assert.hasText(queue, "Azure Service Bus queue must not be empty");
            return new ServiceBusClientBuilder().connectionString(connectionString).sender().queueName(queue)
                    .buildClient();
        }
    }
}
