package com.optimalleads.chat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;

import an.awesome.pipelinr.Pipeline;
import com.azure.messaging.servicebus.ServiceBusMessage;
import com.azure.messaging.servicebus.ServiceBusSenderClient;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.optimalleads.chat.application.command.conversation.CreateConversationCommand;
import com.optimalleads.core.messaging.OutboxDispatcher;
import com.optimalleads.core.messaging.persistence.OutboxRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest(properties = {
        "CHAT_PERSISTENCE_PROVIDER=memory",
        "spring.datasource.url=jdbc:h2:mem:servicebus-test;MODE=MSSQLServer",
        "optimalleads.messaging.provider=azure-service-bus",
        "optimalleads.outbox.enabled=false"
})
class ServiceBusChatIntegrationTest {
    @Autowired Pipeline pipeline;
    @Autowired OutboxDispatcher dispatcher;
    @Autowired OutboxRepository outbox;
    @Autowired ObjectMapper objectMapper;
    @MockitoBean ServiceBusSenderClient sender;

    @Test
    void retriesAfterServiceBusFailureAndSendsJson() throws Exception {
        var conversation = pipeline.send(new CreateConversationCommand("Service Bus test", null)).get();
        doThrow(new IllegalStateException("Service Bus unavailable")).when(sender).sendMessage(any(ServiceBusMessage.class));

        assertThatThrownBy(() -> dispatcher.flush())
                .isInstanceOf(IllegalStateException.class).hasMessage("Service Bus unavailable");
        assertThat(outbox.findTop100ByPublishedAtIsNullOrderByCreatedAtAsc()).hasSize(1);

        reset(sender);
        assertThat(dispatcher.flush()).isEqualTo(1);
        assertThat(outbox.findTop100ByPublishedAtIsNullOrderByCreatedAtAsc()).isEmpty();
        var message = ArgumentCaptor.forClass(ServiceBusMessage.class);
        verify(sender).sendMessage(message.capture());
        assertThat(message.getValue().getContentType()).isEqualTo("application/json");
        assertThat(message.getValue().getBody().toString())
                .contains("\"event_name\":\"ConversationCreated\"", conversation.getId().toString());
        assertThat(message.getValue().getMessageId()).isEqualTo(objectMapper
                .readTree(message.getValue().getBody().toString()).path("event_id").asText());
    }
}
