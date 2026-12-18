package com.optimalleads.leads.infrastructure.messaging.rabbitmq.publisher;

import com.optimalleads.core.messaging.port.MessagePublisher;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.stereotype.Component;

@Component
public class RabbitOutboxPublisher implements MessagePublisher {
    private final RabbitTemplate rabbit;
    private final String queue;

    public RabbitOutboxPublisher(RabbitTemplate rabbit, @Value("${optimalleads.leads.queue}") String queue) {
        this.rabbit = rabbit;
        this.queue = queue;
    }

    @Override
    public void publish(String key, String body) {
        CorrelationData correlation = new CorrelationData(key);
        rabbit.convertAndSend("", queue, body, correlation);
        try {
            var confirm = correlation.getFuture().get(30, TimeUnit.SECONDS);
            if (!confirm.isAck() || correlation.getReturned() != null) {
                throw new IllegalStateException("RabbitMQ rejected or returned event " + key);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("RabbitMQ publication interrupted", e);
        } catch (ExecutionException | TimeoutException e) {
            throw new IllegalStateException("RabbitMQ publication failed", e);
        }
    }

    @Configuration
    static class QueueConfiguration {
        @Bean
        Queue leadsQueue(@Value("${optimalleads.leads.queue}") String name) {
            return QueueBuilder.durable(name).deadLetterExchange(name + ".dlx")
                    .deadLetterRoutingKey(name + ".dlq").build();
        }
    }
}
