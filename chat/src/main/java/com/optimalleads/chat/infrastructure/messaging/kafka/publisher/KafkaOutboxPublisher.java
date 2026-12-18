package com.optimalleads.chat.infrastructure.messaging.kafka.publisher;

import com.optimalleads.core.messaging.port.MessagePublisher;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.util.Assert;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "optimalleads.messaging.provider", havingValue = "kafka", matchIfMissing = true)
public class KafkaOutboxPublisher implements MessagePublisher {
    private final KafkaTemplate<String, String> kafka;
    private final String topic;

    public KafkaOutboxPublisher(KafkaTemplate<String, String> kafka,
                                @Value("${optimalleads.chat.topic}") String topic) {
        Assert.hasText(topic, "Kafka topic must not be empty");
        this.kafka = kafka;
        this.topic = topic;
    }

    @Override
    public void publish(String key, String body) {
        try {
            kafka.send(topic, key, body).get(30, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Kafka publication interrupted", e);
        } catch (ExecutionException | TimeoutException e) {
            throw new IllegalStateException("Kafka publication failed", e);
        }
    }
}
