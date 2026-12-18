package com.optimalleads.chat;

import static org.assertj.core.api.Assertions.assertThat;

import an.awesome.pipelinr.Pipeline;
import com.optimalleads.chat.application.command.conversation.CreateConversationCommand;
import com.optimalleads.core.messaging.OutboxDispatcher;
import com.optimalleads.core.messaging.persistence.OutboxRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.utility.DockerImageName;

@EnabledIfEnvironmentVariable(named = "RUN_BROKER_INTEGRATION_TESTS", matches = "true")
@Testcontainers
@SpringBootTest(properties = {
        "CHAT_PERSISTENCE_PROVIDER=memory",
        "spring.datasource.url=jdbc:h2:mem:kafka-test;MODE=MSSQLServer",
        "optimalleads.messaging.provider=kafka",
        "optimalleads.chat.topic=chat-integration-test",
        "optimalleads.outbox.enabled=false"
})
class KafkaBrokerIntegrationTest {
    @Container
    static final KafkaContainer kafka = new KafkaContainer(DockerImageName.parse("apache/kafka:3.8.1"));

    @DynamicPropertySource
    static void kafkaProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.kafka.bootstrap-servers", kafka::getBootstrapServers);
    }

    @Autowired Pipeline pipeline;
    @Autowired OutboxDispatcher dispatcher;
    @Autowired OutboxRepository outbox;

    @Test
    void publishesPersistedEventToKafka() {
        var conversation = pipeline.send(new CreateConversationCommand("Kafka test", null)).get();
        assertThat(dispatcher.flush()).isEqualTo(1);
        assertThat(outbox.findTop100ByPublishedAtIsNullOrderByCreatedAtAsc()).isEmpty();

        var properties = Map.<String, Object>of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, kafka.getBootstrapServers(),
                ConsumerConfig.GROUP_ID_CONFIG, UUID.randomUUID().toString(),
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest",
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        try (var consumer = new KafkaConsumer<String, String>(properties)) {
            consumer.subscribe(List.of("chat-integration-test"));
            Instant deadline = Instant.now().plusSeconds(30);
            while (Instant.now().isBefore(deadline)) {
                var records = consumer.poll(Duration.ofSeconds(1));
                if (!records.isEmpty()) {
                    var message = records.iterator().next();
                    assertThat(message.key()).isEqualTo(conversation.getId().toString());
                    assertThat(message.value()).contains("\"event_name\":\"ConversationCreated\"");
                    return;
                }
            }
        }
        throw new AssertionError("Kafka did not deliver the event");
    }
}
