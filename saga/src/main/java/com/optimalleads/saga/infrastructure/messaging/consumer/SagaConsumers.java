package com.optimalleads.saga.infrastructure.messaging.consumer;

import an.awesome.pipelinr.Pipeline;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.optimalleads.core.application.AppError;
import com.optimalleads.core.messaging.EventEnvelope;
import com.optimalleads.saga.application.command.HandleSagaEventCommand;
import com.rabbitmq.client.Channel;
import io.vavr.control.Either;
import java.io.IOException;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

@Component
public class SagaConsumers {
    private static final Logger log = LoggerFactory.getLogger(SagaConsumers.class);
    private static final String VALIDATION_ERRORS_HEADER = "optimalleads-validation-errors";

    private final ObjectMapper objectMapper;
    private final Pipeline pipeline;
    private final KafkaTemplate<String, String> kafka;

    public SagaConsumers(ObjectMapper objectMapper, Pipeline pipeline,
                         KafkaTemplate<String, String> kafka) {
        this.objectMapper = objectMapper;
        this.pipeline = pipeline;
        this.kafka = kafka;
    }

    @KafkaListener(topics = "${optimalleads.chat.topic}", groupId = "${optimalleads.chat.group}")
    public void chat(ConsumerRecord<String, String> record) {
        Either<List<AppError>, Void> result = handle(record.value());
        if (result.isLeft()) {
            rejectKafkaRecord(record, result.getLeft());
        }
    }

    @RabbitListener(queues = "${optimalleads.leads.queue}")
    public void leads(String body, Channel channel, @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag)
            throws IOException {
        Either<List<AppError>, Void> result = handle(body);
        if (result.isLeft()) {
            log.warn("Rejecting invalid RabbitMQ event: {}", result.getLeft());
            channel.basicReject(deliveryTag, false);
        } else {
            channel.basicAck(deliveryTag, false);
        }
    }

    private Either<List<AppError>, Void> handle(String body) {
        try {
            EventEnvelope event = objectMapper.readValue(body, EventEnvelope.class);
            return pipeline.send(new HandleSagaEventCommand(event));
        } catch (JsonProcessingException e) {
            return Either.left(List.of(new AppError(AppError.Kind.VALIDATION, "InvalidJson",
                    "Event body is not valid JSON", "body")));
        }
    }

    private void rejectKafkaRecord(ConsumerRecord<String, String> record, List<AppError> errors) {
        String topic = record.topic() + ".DLT";
        try {
            byte[] errorDetails = objectMapper.writeValueAsBytes(errors);
            ProducerRecord<String, String> rejected =
                    new ProducerRecord<>(topic, record.partition(), record.key(), record.value());
            rejected.headers().add(VALIDATION_ERRORS_HEADER, errorDetails);
            kafka.send(rejected).get(30, TimeUnit.SECONDS);
            log.warn("Published invalid Kafka event to {}: {}", topic, errors);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not serialize Kafka validation errors", exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while publishing invalid event to Kafka DLT", exception);
        } catch (ExecutionException | TimeoutException exception) {
            throw new IllegalStateException("Could not publish invalid event to Kafka DLT", exception);
        }
    }
}
