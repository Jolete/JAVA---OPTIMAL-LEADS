package com.optimalleads.chat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import an.awesome.pipelinr.Pipeline;
import com.optimalleads.chat.application.command.conversation.CreateConversationCommand;
import com.optimalleads.chat.application.query.conversation.GetConversationQuery;
import com.optimalleads.chat.domain.conversation.Conversation;
import com.optimalleads.chat.domain.conversation.valueobject.ConversationId;
import com.optimalleads.chat.infrastructure.messaging.memory.InMemoryOutboxPublisher;
import com.optimalleads.core.application.port.UnitOfWork;
import com.optimalleads.core.application.port.AggregateRepository;
import com.optimalleads.core.application.port.EventOutbox;
import com.optimalleads.core.messaging.EventEnvelope;
import com.optimalleads.core.messaging.OutboxDispatcher;
import com.optimalleads.core.messaging.persistence.OutboxRepository;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.annotation.DirtiesContext;

@SpringBootTest(properties = {
        "CHAT_PERSISTENCE_PROVIDER=sqlite",
        "optimalleads.messaging.provider=memory",
        "optimalleads.outbox.enabled=false"
})
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class SqliteChatIntegrationTest {
    @TempDir
    static Path databaseDirectory;

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> "jdbc:sqlite:" + databaseDirectory.resolve("chat.db"));
    }

    @Autowired Pipeline pipeline;
    @Autowired OutboxRepository outbox;
    @Autowired OutboxDispatcher dispatcher;
    @Autowired InMemoryOutboxPublisher publisher;
    @Autowired UnitOfWork unitOfWork;
    @Autowired EventOutbox eventOutbox;
    @Autowired AggregateRepository<Conversation, ConversationId> conversations;

    @Test
    void persistsConversationAndPublishesOutboxEvent() throws Exception {
        var created = pipeline.send(new CreateConversationCommand("Conversa amb à i 🚲", "sqlite-test")).get();
        var loaded = pipeline.send(new GetConversationQuery(created.getId().toString())).get();
        assertThat(loaded.getTitle()).isEqualTo("Conversa amb à i 🚲");
        assertThat(outbox.findTop100ByPublishedAtIsNullOrderByCreatedAtAsc()).hasSize(1);
        assertThat(dispatcher.flush()).isEqualTo(1);
        assertThat(outbox.findTop100ByPublishedAtIsNullOrderByCreatedAtAsc()).isEmpty();
        assertThat(publisher.published()).singleElement().satisfies(message -> {
            assertThat(message.key()).isEqualTo(created.getId().toString());
            assertThat(message.body()).contains("\"event_name\":\"ConversationCreated\"");
        });
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + databaseDirectory.resolve("chat.db"));
             var statement = connection.prepareStatement("SELECT title FROM conversations WHERE id = ?")) {
            statement.setString(1, created.getId().toString());
            try (var rows = statement.executeQuery()) {
                assertThat(rows.next()).isTrue();
                assertThat(rows.getString(1)).isEqualTo("Conversa amb à i 🚲");
            }
        }

        assertThatThrownBy(() -> unitOfWork.execute(() -> {
            var other = conversations.save(Conversation.create("Rolled back"));
            eventOutbox.add(EventEnvelope.domain(other.getId().toString(), "Test", null, Map.of()));
            throw new IllegalStateException("rollback");
        })).isInstanceOf(IllegalStateException.class).hasMessage("rollback");
        assertThat(conversations.count()).isEqualTo(1);
        assertThat(outbox.count()).isEqualTo(1);
    }
}
