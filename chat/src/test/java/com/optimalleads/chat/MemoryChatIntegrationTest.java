package com.optimalleads.chat;

import static org.assertj.core.api.Assertions.assertThat;

import an.awesome.pipelinr.Pipeline;
import com.optimalleads.chat.application.command.conversation.CreateConversationCommand;
import com.optimalleads.chat.infrastructure.messaging.memory.InMemoryOutboxPublisher;
import com.optimalleads.core.messaging.OutboxDispatcher;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;

@SpringBootTest(properties = {
        "CHAT_PERSISTENCE_PROVIDER=memory",
        "optimalleads.messaging.provider=memory",
        "optimalleads.outbox.enabled=false"
})
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class MemoryChatIntegrationTest {
    @Autowired Pipeline pipeline;
    @Autowired OutboxDispatcher dispatcher;
    @Autowired InMemoryOutboxPublisher publisher;

    @Test
    void createsAndDispatchesInMemory() {
        var result = pipeline.send(new CreateConversationCommand("Memory conversation", null));
        assertThat(result.isRight()).isTrue();
        assertThat(dispatcher.flush()).isEqualTo(1);
        assertThat(publisher.published()).singleElement().satisfies(message ->
                assertThat(message.body()).contains("\"event_name\":\"ConversationCreated\""));
    }
}
