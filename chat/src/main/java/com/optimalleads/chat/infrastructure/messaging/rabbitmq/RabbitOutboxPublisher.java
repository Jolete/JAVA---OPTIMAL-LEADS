package com.optimalleads.chat.infrastructure.messaging.rabbitmq;

import com.optimalleads.core.messaging.port.MessagePublisher;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.stereotype.Component;
import org.springframework.util.Assert;

@Component
@ConditionalOnProperty(name = "optimalleads.messaging.provider", havingValue = "rabbitmq")
public class RabbitOutboxPublisher implements MessagePublisher {
    private final RabbitTemplate rabbit;
    private final String queue;

    public RabbitOutboxPublisher(RabbitTemplate rabbit, CachingConnectionFactory connectionFactory,
                                 @Value("${optimalleads.messaging.queue}") String queue) {
        Assert.hasText(queue, "RabbitMQ queue must not be empty");
        Assert.state(connectionFactory.isPublisherConfirms() && connectionFactory.isPublisherReturns(),
                "RabbitMQ requires correlated publisher confirms and publisher returns");
        rabbit.setMandatory(true);
        this.rabbit = rabbit;
        this.queue = queue;
    }

    @Override
    public void publish(String key, String body) {
        CorrelationData correlation = new CorrelationData();
        rabbit.convertAndSend("", queue, body, message -> {
            message.getMessageProperties().setContentType(MessageProperties.CONTENT_TYPE_JSON);
            return message;
        }, correlation);
        try {
            var confirmation = correlation.getFuture().get(30, TimeUnit.SECONDS);
            if (!confirmation.isAck() || correlation.getReturned() != null) {
                throw new IllegalStateException("RabbitMQ rejected or returned event for " + key);
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("RabbitMQ publication interrupted", exception);
        } catch (ExecutionException | TimeoutException exception) {
            throw new IllegalStateException("RabbitMQ publication failed", exception);
        }
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnProperty(name = "optimalleads.messaging.provider", havingValue = "rabbitmq")
    static class QueueConfiguration {
        @Bean
        Queue chatQueue(@Value("${optimalleads.messaging.queue}") String name) {
            return QueueBuilder.durable(name).build();
        }
    }
}
