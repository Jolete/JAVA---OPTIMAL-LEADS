package com.optimalleads.saga.infrastructure.messaging.configuration;

import org.apache.kafka.common.TopicPartition;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

@Configuration
public class BrokerConfiguration {
    @Bean
    DefaultErrorHandler kafkaErrorHandler(KafkaTemplate<String, String> kafka) {
        var recoverer = new DeadLetterPublishingRecoverer(kafka,
                (record, exception) -> new TopicPartition(record.topic() + ".DLT", record.partition()));
        recoverer.setFailIfSendResultIsError(true);
        return new DefaultErrorHandler(recoverer, new FixedBackOff(1000L, 2L));
    }

    @Bean
    DirectExchange deadLetterExchange(@Value("${optimalleads.leads.queue}") String queue) {
        return new DirectExchange(queue + ".dlx", true, false);
    }

    @Bean
    Queue leadsQueue(@Value("${optimalleads.leads.queue}") String queue) {
        return QueueBuilder.durable(queue).deadLetterExchange(queue + ".dlx")
                .deadLetterRoutingKey(queue + ".dlq").build();
    }

    @Bean
    Queue deadLetterQueue(@Value("${optimalleads.leads.queue}") String queue) {
        return QueueBuilder.durable(queue + ".dlq").build();
    }

    @Bean
    Binding deadLetterBinding(Queue deadLetterQueue, DirectExchange deadLetterExchange,
                              @Value("${optimalleads.leads.queue}") String queue) {
        return BindingBuilder.bind(deadLetterQueue).to(deadLetterExchange).with(queue + ".dlq");
    }
}
