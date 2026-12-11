package com.optimalleads.chat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.optimalleads.chat.domain.conversation.Conversation;
import com.optimalleads.chat.application.service.ChatService;
import com.optimalleads.chat.infrastructure.messaging.kafka.publisher.KafkaOutboxPublisher;
import com.optimalleads.chat.infrastructure.persistence.conversation.entity.ConversationEntity;
import com.optimalleads.core.messaging.OutboxRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.data.jpa.repository.support.JpaRepositoryImplementation;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:chat;MODE=MSSQLServer;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=validate",
        "optimalleads.outbox.enabled=false"
})
@AutoConfigureMockMvc
class ChatIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired OutboxRepository outbox;
    @Autowired JpaRepositoryImplementation<ConversationEntity, String> persistedConversations;
    @Autowired ChatService service;
    @MockitoBean KafkaOutboxPublisher publisher;

    @BeforeEach
    void clear() {
        outbox.deleteAll();
        persistedConversations.deleteAll();
    }

    @Test
    void createsConversationAndPersistsEvent() throws Exception {
        mvc.perform(post("/conversations").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Hola\",\"correlation_id\":\"flow-1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Hola"))
                .andExpect(jsonPath("$.conversation_id").isNotEmpty());
        assertThat(persistedConversations.count()).isEqualTo(1);
        assertThat(outbox.findTop100ByPublishedAtIsNullOrderByCreatedAtAsc()).singleElement()
                .satisfies(event -> assertThat(event.getBody())
                        .contains("\"event_name\":\"ConversationCreated\"", "\"correlation_id\":\"flow-1\""));
    }

    @Test
    void rejectsBlankTitleWithoutPersisting() throws Exception {
        mvc.perform(post("/conversations").contentType(MediaType.APPLICATION_JSON).content("{\"title\":\" \"}"))
                .andExpect(status().isUnprocessableEntity());
        assertThat(persistedConversations.count()).isZero();
        assertThat(outbox.count()).isZero();
    }

    @Test
    void mapsConversationIdAndMessagesInDetailAndListResponses() throws Exception {
        Conversation created = service.create(new ChatService.Create("Mapping test", "mapping-flow"));
        service.append(created.getId().toString(), "First message", "mapping-flow");
        service.append(created.getId().toString(), "Second message", "mapping-flow");

        mvc.perform(get("/conversations/{id}", created.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conversation_id").value(created.getId().toString()))
                .andExpect(jsonPath("$.title").value("Mapping test"))
                .andExpect(jsonPath("$.messages[0]").value("First message"))
                .andExpect(jsonPath("$.messages[1]").value("Second message"));
        mvc.perform(get("/conversations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].conversation_id").value(created.getId().toString()))
                .andExpect(jsonPath("$[0].messages.length()").value(2));
    }

    @Test
    void exposesOpenApiDescription() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/conversations']").exists());
    }

    @Test
    void updateAndDeleteProduceEventsWithCorrelationId() {
        Conversation created = service.create(new ChatService.Create("Original", "create-flow"));
        service.update(created.getId().toString(), "Updated", null, java.util.List.of("Hello"), "update-flow");
        service.delete(created.getId().toString(), "delete-flow");
        assertThat(outbox.findTop100ByPublishedAtIsNullOrderByCreatedAtAsc()).extracting(event -> event.getBody())
                .anySatisfy(body -> assertThat(body).contains("\"event_name\":\"ConversationUpdated\"",
                        "\"correlation_id\":\"update-flow\"", "\"summary\":null"))
                .anySatisfy(body -> assertThat(body).contains("\"event_name\":\"ConversationDeleted\"",
                        "\"correlation_id\":\"delete-flow\""));
    }

}
