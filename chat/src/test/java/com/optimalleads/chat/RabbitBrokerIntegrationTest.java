package com.optimalleads.chat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import an.awesome.pipelinr.Pipeline;
import com.optimalleads.chat.application.command.conversation.CreateConversationCommand;
import com.optimalleads.chat.infrastructure.messaging.rabbitmq.RabbitOutboxPublisher;
import com.optimalleads.core.messaging.OutboxDispatcher;
import com.optimalleads.core.messaging.persistence.OutboxRepository;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.RabbitMQContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

@EnabledIfEnvironmentVariable(named = "RUN_BROKER_INTEGRATION_TESTS", matches = "true")
@Testcontainers
@SpringBootTest(properties = {
        "CHAT_PERSISTENCE_PROVIDER=memory",
        "spring.datasource.url=jdbc:h2:mem:rabbit-test;MODE=MSSQLServer",
        "optimalleads.messaging.provider=rabbitmq",
        "optimalleads.messaging.queue=chat-integration-test",
        "optimalleads.outbox.enabled=false"
})
class RabbitBrokerIntegrationTest {
    @Container
    static final RabbitMQContainer rabbit = new RabbitMQContainer(DockerImageName.parse("rabbitmq:3-management"));

    @DynamicPropertySource
    static void rabbitProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.rabbitmq.host", rabbit::getHost);
        registry.add("spring.rabbitmq.port", rabbit::getAmqpPort);
        registry.add("spring.rabbitmq.username", rabbit::getAdminUsername);
        registry.add("spring.rabbitmq.password", rabbit::getAdminPassword);
    }

    @Autowired Pipeline pipeline;
    @Autowired OutboxDispatcher dispatcher;
    @Autowired OutboxRepository outbox;
    @Autowired RabbitTemplate rabbitTemplate;
    @Autowired CachingConnectionFactory connectionFactory;

    @Test
    void publishesPersistedEventToRabbitMq() {
        var conversation = pipeline.send(new CreateConversationCommand("RabbitMQ test", null)).get();
        assertThat(dispatcher.flush()).isEqualTo(1);
        assertThat(outbox.findTop100ByPublishedAtIsNullOrderByCreatedAtAsc()).isEmpty();
        var message = rabbitTemplate.receive("chat-integration-test", 10_000);
        assertThat(message).isNotNull();
        assertThat(new String(message.getBody(), StandardCharsets.UTF_8))
                .contains("\"event_name\":\"ConversationCreated\"", conversation.getId().toString());
    }

    @Test
    void rejectsAnUnroutableMessage() {
        var publisher = new RabbitOutboxPublisher(rabbitTemplate, connectionFactory, "missing-" + UUID.randomUUID());
        assertThatThrownBy(() -> publisher.publish("aggregate", "{}"))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("returned");
    }
}
