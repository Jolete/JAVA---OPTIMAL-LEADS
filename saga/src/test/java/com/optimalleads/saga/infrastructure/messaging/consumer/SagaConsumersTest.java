package com.optimalleads.saga.infrastructure.messaging.consumer;

import an.awesome.pipelinr.Pipeline;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.optimalleads.core.application.AppError;
import com.optimalleads.saga.application.command.HandleSagaEventCommand;
import com.rabbitmq.client.Channel;
import io.vavr.control.Either;
import java.util.List;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.KafkaTemplate;

class SagaConsumersTest {
    private static final String EVENT_JSON = """
            {"event_id":"event-1","aggregate_id":"conversation-1","event_name":"ConversationCreated",
             "event_kind":"domain","correlation_id":"flow-1","payload":{"conversation_id":"conversation-1","title":"Test"}}
            """;

    @Test
    void routesTypedKafkaValidationErrorsToDeadLetterTopic() {
        ObjectMapper objectMapper = new ObjectMapper();
        Pipeline pipeline = mock(Pipeline.class);
        KafkaTemplate<String, String> kafka = mock(KafkaTemplate.class);
        var errors = List.of(new AppError(AppError.Kind.VALIDATION, "NotBlank", "Required", "eventId"));
        when(pipeline.send(any(HandleSagaEventCommand.class))).thenReturn(Either.left(errors));
        when(kafka.send(any(ProducerRecord.class)))
                .thenReturn(CompletableFuture.completedFuture(null));

        SagaConsumers consumers = new SagaConsumers(objectMapper, pipeline, kafka);
        consumers.chat(new ConsumerRecord<>("optimalleads.chat.events", 2, 17L, "key", EVENT_JSON));

        var captor = org.mockito.ArgumentCaptor.forClass(ProducerRecord.class);
        verify(kafka).send(captor.capture());
        ProducerRecord<?, ?> rejected = captor.getValue();
        assertThat(rejected.topic()).isEqualTo("optimalleads.chat.events.DLT");
        assertThat(rejected.partition()).isEqualTo(2);
        assertThat(rejected.key()).isEqualTo("key");
        assertThat(new String(rejected.headers().lastHeader("optimalleads-validation-errors").value(),
                StandardCharsets.UTF_8))
                .contains("NotBlank", "eventId");
    }

    @Test
    void propagatesKafkaDeadLetterPublishFailure() {
        ObjectMapper objectMapper = new ObjectMapper();
        Pipeline pipeline = mock(Pipeline.class);
        KafkaTemplate<String, String> kafka = mock(KafkaTemplate.class);
        when(pipeline.send(any(HandleSagaEventCommand.class))).thenReturn(Either.left(List.of(
                new AppError(AppError.Kind.VALIDATION, "NotBlank", "Required", "eventId"))));
        when(kafka.send(any(ProducerRecord.class)))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("DLT unavailable")));

        SagaConsumers consumers = new SagaConsumers(objectMapper, pipeline, kafka);

        assertThatThrownBy(() ->
                consumers.chat(new ConsumerRecord<>("optimalleads.chat.events", 2, 17L, "key", EVENT_JSON)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Could not publish invalid event to Kafka DLT");
    }

    @Test
    void rejectsTypedRabbitValidationErrorsWithoutRequeue() throws Exception {
        ObjectMapper objectMapper = new ObjectMapper();
        Pipeline pipeline = mock(Pipeline.class);
        KafkaTemplate<String, String> kafka = mock(KafkaTemplate.class);
        Channel channel = mock(Channel.class);
        when(pipeline.send(any(HandleSagaEventCommand.class)))
                .thenReturn(Either.left(List.of(
                        new AppError(AppError.Kind.VALIDATION, "NotBlank", "Required", "eventId"))));

        SagaConsumers consumers = new SagaConsumers(objectMapper, pipeline, kafka);
        consumers.leads(EVENT_JSON, channel, 42L);

        verify(channel).basicReject(42L, false);
    }

    @Test
    void acknowledgesRabbitMessagesOnlyAfterSuccessfulHandling() throws Exception {
        ObjectMapper objectMapper = new ObjectMapper();
        Pipeline pipeline = mock(Pipeline.class);
        KafkaTemplate<String, String> kafka = mock(KafkaTemplate.class);
        Channel channel = mock(Channel.class);
        when(pipeline.send(any(HandleSagaEventCommand.class))).thenReturn(Either.right(null));

        SagaConsumers consumers = new SagaConsumers(objectMapper, pipeline, kafka);
        consumers.leads(EVENT_JSON, channel, 42L);

        verify(channel).basicAck(42L, false);
    }

}
