package com.optimalleads.chat;

import an.awesome.pipelinr.Pipeline;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.AdditionalAnswers.delegatesTo;

import com.optimalleads.chat.domain.conversation.Conversation;
import com.optimalleads.chat.application.event.ConversationEventHandler;
import com.optimalleads.chat.application.event.ConversationEvents;
import com.optimalleads.chat.domain.conversation.ConversationErrors;
import com.optimalleads.chat.domain.conversation.event.ConversationCreated;
import com.optimalleads.chat.domain.conversation.event.ConversationUpdated;
import com.optimalleads.chat.domain.conversation.valueobject.ConversationId;
import com.optimalleads.chat.application.command.conversation.CreateConversationCommand;
import com.optimalleads.chat.application.command.conversation.UpdateConversationCommand;
import com.optimalleads.chat.application.command.conversation.AppendConversationMessageCommand;
import com.optimalleads.chat.application.command.conversation.DeleteConversationCommand;
import com.optimalleads.chat.infrastructure.messaging.kafka.publisher.KafkaOutboxPublisher;
import com.optimalleads.chat.infrastructure.persistence.conversation.entity.ConversationEntity;
import com.optimalleads.core.messaging.persistence.OutboxRepository;
import com.optimalleads.core.messaging.OutboxDispatcher;
import com.optimalleads.core.messaging.port.MessagePublisher;
import com.optimalleads.core.application.port.AggregateRepository;
import com.optimalleads.core.application.AppError;
import com.optimalleads.core.application.port.UnitOfWork;
import com.optimalleads.core.application.query.QuerySpecification;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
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
    @Autowired OutboxDispatcher dispatcher;
    @Autowired JpaRepositoryImplementation<ConversationEntity, String> persistedConversations;
    @Autowired Pipeline pipeline;
    @Autowired UnitOfWork unitOfWork;
    @Autowired ConversationEvents conversationEvents;
    @Autowired AggregateRepository<Conversation, ConversationId> conversations;
    @Autowired ObjectMapper objectMapper;
    @MockitoBean KafkaOutboxPublisher publisher;
    @MockitoSpyBean ConversationEventHandler eventHandler;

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
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errors[0].field").value("title"))
                .andExpect(jsonPath("$.errors[0].code").value("NotBlank"))
                .andExpect(jsonPath("$.errors[0].message").value(ConversationErrors.TITLE_REQUIRED));
        assertThat(persistedConversations.count()).isZero();
        assertThat(outbox.count()).isZero();
    }

    @Test
    void failedPublicationLeavesEventPendingForRetry() {
        create("Retry", null);
        doThrow(new IllegalStateException("broker unavailable")).when(publisher).publish(anyString(), anyString());
        assertThatThrownBy(() -> dispatcher.flush())
                .isInstanceOf(IllegalStateException.class).hasMessage("broker unavailable");
        assertThat(outbox.findTop100ByPublishedAtIsNullOrderByCreatedAtAsc()).hasSize(1);
        reset(publisher);
        assertThat(dispatcher.flush()).isEqualTo(1);
        assertThat(outbox.findTop100ByPublishedAtIsNullOrderByCreatedAtAsc()).isEmpty();
    }

    @Test
    void failingToWriteTheDomainEventRollsBackTheConversation() {
        doThrow(new IllegalStateException("outbox unavailable")).when(eventHandler).handle(org.mockito.ArgumentMatchers.any());
        try {
            assertThatThrownBy(() -> pipeline.send(new CreateConversationCommand("Rollback", null)))
                    .isInstanceOf(IllegalStateException.class).hasMessage("outbox unavailable");
            assertThat(persistedConversations.count()).isZero();
            assertThat(outbox.count()).isZero();
        } finally {
            reset(eventHandler);
        }
    }

    @Test
    void domainEventsCaptureTheStateAtTheTimeOfEachChange() {
        Conversation conversation = Conversation.create("  Title  ");
        conversation.append("  Message  ");
        conversation.update("New", "Summary", List.of("First"));
        conversation.append("Later");

        assertThat(conversation.getDomainEvents()).hasSize(4);
        assertThat(conversation.getDomainEvents().get(0)).isInstanceOfSatisfying(
                ConversationCreated.class, event -> {
                    assertThat(event.eventId()).isNotNull();
                    assertThat(event.occurredAt()).isNotNull();
                    assertThat(event.title()).isEqualTo("  Title  ");
                });
        assertThat(conversation.getDomainEvents().get(2)).isInstanceOfSatisfying(
                ConversationUpdated.class, event -> assertThat(event.messages()).containsExactly("First"));
        assertThat(Conversation.restore(conversation.getId(), "Restored", null, List.of()).getDomainEvents()).isEmpty();
    }

    @Test
    void clearsEventsOnlyAfterTheTransactionCommits() throws Exception {
        Conversation rolledBack = Conversation.create("Rollback");
        var domainEvent = rolledBack.getDomainEvents().getFirst();
        assertThatThrownBy(() -> unitOfWork.execute(() -> {
            conversationEvents.publish(rolledBack, null);
            throw new IllegalStateException("rollback");
        })).isInstanceOf(IllegalStateException.class).hasMessage("rollback");
        assertThat(rolledBack.getDomainEvents()).hasSize(1);
        assertThat(outbox.count()).isZero();

        unitOfWork.execute(() -> {
            conversationEvents.publish(rolledBack, null);
            assertThat(rolledBack.getDomainEvents()).hasSize(1);
            return null;
        });
        assertThat(rolledBack.getDomainEvents()).isEmpty();
        var savedEvent = outbox.findTop100ByPublishedAtIsNullOrderByCreatedAtAsc();
        assertThat(savedEvent).hasSize(1);
        var envelope = objectMapper.readTree(savedEvent.getFirst().getBody());
        assertThat(envelope.path("event_id").asText()).isEqualTo(domainEvent.eventId().toString());
        assertThat(envelope.path("occurred_at").asText()).isEqualTo(domainEvent.occurredAt().toString());
    }

    @Test
    void concurrentDispatchersDoNotPublishTheSamePendingEvent() throws Exception {
        create("Concurrent dispatch", null);
        var barrier = new CyclicBarrier(2);
        OutboxRepository gated = mock(OutboxRepository.class, delegatesTo(outbox));
        doAnswer(invocation -> {
            var pending = outbox.findTop100ByPublishedAtIsNullOrderByCreatedAtAsc();
            barrier.await(20, TimeUnit.SECONDS);
            return pending;
        }).when(gated).findTop100ByPublishedAtIsNullOrderByCreatedAtAsc();

        var calls = new AtomicInteger();
        MessagePublisher countingPublisher = (key, body) -> calls.incrementAndGet();
        var first = new OutboxDispatcher(gated, unitOfWork, countingPublisher, true);
        var second = new OutboxDispatcher(gated, unitOfWork, countingPublisher, true);
        var executor = Executors.newFixedThreadPool(2);
        try {
            var one = executor.submit(first::flush);
            var two = executor.submit(second::flush);
            assertThat(one.get(30, TimeUnit.SECONDS) + two.get(30, TimeUnit.SECONDS)).isEqualTo(1);
            assertThat(calls).hasValue(1);
            assertThat(outbox.findTop100ByPublishedAtIsNullOrderByCreatedAtAsc()).isEmpty();
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void reportsEveryInvalidFieldInTheHttpResponse() throws Exception {
        mvc.perform(post("/conversations").contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                java.util.Map.of("title", " ", "correlation_id", "x".repeat(101)))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errors.length()").value(2))
                .andExpect(jsonPath("$.errors[0].field").value("correlationId"))
                .andExpect(jsonPath("$.errors[1].field").value("title"));
        assertThat(persistedConversations.count()).isZero();
        assertThat(outbox.count()).isZero();
    }

    @Test
    void missingConversationProducesNotFoundError() throws Exception {
        mvc.perform(get("/conversations/{id}", UUID.randomUUID().toString()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("conversation.not_found"));
    }

    @Test
    void rejectsMalformedAndEmptyConversationIdsAcrossOperations() throws Exception {
        String invalid = "not-an-id";
        mvc.perform(get("/conversations/{id}", invalid))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errors[0].field").value("conversationId"))
                .andExpect(jsonPath("$.errors[0].code").value("RequiredUuid"));
        mvc.perform(post("/conversations/{id}/messages", invalid).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"Hello\"}"))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(put("/conversations/{id}", "00000000-0000-0000-0000-000000000000")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Test\"}"))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(delete("/conversations/{id}", "1-1-1-1-1"))
                .andExpect(status().isUnprocessableEntity());
        assertThat(persistedConversations.count()).isZero();
        assertThat(outbox.count()).isZero();
        assertThatThrownBy(() -> ConversationId.parse("00000000-0000-0000-0000-000000000000"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ConversationId.parse("1-1-1-1-1")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void optionalTextMustNotBeBlankWhenProvided() throws Exception {
        mvc.perform(post("/conversations").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Test\",\"correlation_id\":\" \"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errors[0].field").value("correlationId"));
        Conversation created = create("Test", null);
        String id = created.getId().toString();
        mvc.perform(put("/conversations/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Test\",\"summary\":\" \"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errors[0].message").value(ConversationErrors.SUMMARY_BLANK));
        mvc.perform(post("/conversations/{id}/messages", id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"Hello\",\"correlation_id\":\"\"}"))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(delete("/conversations/{id}", id).param("correlation_id", " "))
                .andExpect(status().isUnprocessableEntity());
        assertThatThrownBy(() -> created.update("Test", " ", null))
                .isInstanceOf(IllegalArgumentException.class).hasMessage(ConversationErrors.SUMMARY_BLANK);
        assertThat(outbox.count()).isEqualTo(1);
    }

    @Test
    void deleteReturnsSuccessOrNotFound() throws Exception {
        Conversation created = create("Delete me", null);
        mvc.perform(delete("/conversations/{id}", created.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("deleted"));
        mvc.perform(delete("/conversations/{id}", created.getId().toString()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("conversation.not_found"));
        assertThat(persistedConversations.count()).isZero();
        assertThat(outbox.count()).isEqualTo(2);
    }

    @Test
    void listsAllOrPagesInRequestedOrder() throws Exception {
        create("Alpha", null);
        create("Beta", null);
        create("Gamma", null);

        mvc.perform(get("/conversations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));
        mvc.perform(get("/conversations/page").param("page", "0").param("size", "2")
                        .param("sort", "title").param("direction", "desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(3))
                .andExpect(jsonPath("$.items[0].title").value("Gamma"))
                .andExpect(jsonPath("$.items[1].title").value("Beta"));
        mvc.perform(get("/conversations/page").param("page", "1").param("size", "2")
                        .param("sort", "title").param("direction", "desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].title").value("Alpha"));
        mvc.perform(get("/conversations/page").param("sort", "unknown"))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(get("/conversations/page").param("size", "101"))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void specificationExampleFindsTitlesWithoutExposingAFilterEndpoint() {
        create("Alpha project", null);
        create("Beta project", null);

        var specification = QuerySpecification.<Conversation>containsIgnoreCase("title", "ALPHA");
        assertThat(conversations.findAll(specification)).extracting(Conversation::getTitle)
                .containsExactly("Alpha project");
    }

    @Test
    void mapsConversationIdAndMessagesInDetailAndListResponses() throws Exception {
        Conversation created = create("Mapping test", "mapping-flow");
        pipeline.send(new AppendConversationMessageCommand(created.getId().toString(), "First message", "mapping-flow"));
        pipeline.send(new AppendConversationMessageCommand(created.getId().toString(), "Second message", "mapping-flow"));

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
        var response = mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/conversations']").exists())
                .andReturn().getResponse().getContentAsString();
        var schemas = objectMapper.readTree(response);
        var createContent = schemas.path("paths").path("/conversations").path("post")
                .path("responses").path("200").path("content").elements().next();
        assertThat(createContent.path("schema").path("$ref").asText()).endsWith("/ConversationResponse");
        var listContent = schemas.path("paths").path("/conversations").path("get")
                .path("responses").path("200").path("content").elements().next();
        assertThat(listContent.path("schema").path("items").path("$ref").asText())
                .endsWith("/ConversationResponse");
        var pageContent = schemas.path("paths").path("/conversations/page").path("get")
                .path("responses").path("200").path("content").elements().next();
        assertThat(pageContent.path("schema").path("$ref").asText()).endsWith("/ConversationPageResponse");
    }

    @Test
    void updateAndDeleteProduceEventsWithCorrelationId() {
        Conversation created = create("Original", "create-flow");
        pipeline.send(new UpdateConversationCommand(created.getId().toString(), "Updated", null,
                java.util.List.of("Hello"), "update-flow"));
        pipeline.send(new DeleteConversationCommand(created.getId().toString(), "delete-flow"));
        assertThat(outbox.findTop100ByPublishedAtIsNullOrderByCreatedAtAsc()).extracting(event -> event.getBody())
                .anySatisfy(body -> assertThat(body).contains("\"event_name\":\"ConversationUpdated\"",
                        "\"correlation_id\":\"update-flow\"", "\"summary\":null"))
                .anySatisfy(body -> assertThat(body).contains("\"event_name\":\"ConversationDeleted\"",
                        "\"correlation_id\":\"delete-flow\""));
    }

    @Test
    void preservesMessageWhitespaceInConversationAndEvents() throws Exception {
        Conversation created = create("Test", null);
        String id = created.getId().toString();
        pipeline.send(new AppendConversationMessageCommand(id, "  Hello  ", null));
        assertThat(pipeline.send(new com.optimalleads.chat.application.query.conversation.GetConversationQuery(id)).get()
                .getMessages()).containsExactly("  Hello  ");
        var appended = outbox.findTop100ByPublishedAtIsNullOrderByCreatedAtAsc().stream()
                .map(event -> {
                    try {
                        return objectMapper.readTree(event.getBody());
                    } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
                        throw new IllegalStateException(e);
                    }
                })
                .filter(event -> event.path("event_name").asText().equals("ConversationMessageAppended"))
                .findFirst().orElseThrow();
        assertThat(appended.path("payload").path("message").asText()).isEqualTo("  Hello  ");

        pipeline.send(new UpdateConversationCommand(id, "Test", null, List.of("  Updated  "), null));
        assertThat(pipeline.send(new com.optimalleads.chat.application.query.conversation.GetConversationQuery(id)).get()
                .getMessages()).containsExactly("  Updated  ");
        var response = mvc.perform(get("/outbox"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        var updated = StreamSupport.stream(objectMapper.readTree(response).spliterator(), false)
                .filter(event -> event.path("event_name").asText().equals("ConversationUpdated"))
                .findFirst().orElseThrow();
        assertThat(updated.path("payload").path("messages").get(0).asText()).isEqualTo("  Updated  ");
    }

    @Test
    void preservesTitleAndSummaryWhitespaceInHttpPersistenceAndEvents() throws Exception {
        var creation = mvc.perform(post("/conversations").contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(java.util.Map.of("title", "  Created  "))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("  Created  "))
                .andReturn().getResponse().getContentAsString();
        String id = objectMapper.readTree(creation).path("conversation_id").asText();

        mvc.perform(put("/conversations/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(java.util.Map.of(
                                "title", "  Updated  ", "summary", "  Summary  "))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("  Updated  "));
        var loaded = pipeline.send(new com.optimalleads.chat.application.query.conversation.GetConversationQuery(id)).get();
        assertThat(loaded.getTitle()).isEqualTo("  Updated  ");
        assertThat(loaded.getSummary()).isEqualTo("  Summary  ");

        var events = outbox.findTop100ByPublishedAtIsNullOrderByCreatedAtAsc();
        var created = objectMapper.readTree(events.stream()
                .filter(event -> event.getBody().contains("\"event_name\":\"ConversationCreated\""))
                .findFirst().orElseThrow().getBody()).path("payload");
        var updated = objectMapper.readTree(events.stream()
                .filter(event -> event.getBody().contains("\"event_name\":\"ConversationUpdated\""))
                .findFirst().orElseThrow().getBody()).path("payload");
        assertThat(created.path("title").asText()).isEqualTo("  Created  ");
        assertThat(updated.path("title").asText()).isEqualTo("  Updated  ");
        assertThat(updated.path("summary").asText()).isEqualTo("  Summary  ");
    }

    @Test
    void countsTitleWhitespaceTowardsTheLengthLimit() throws Exception {
        String title = " " + "x".repeat(Conversation.TITLE_MAX_LENGTH);
        assertThatThrownBy(() -> Conversation.create(title)).isInstanceOf(IllegalArgumentException.class)
                .hasMessage(ConversationErrors.TITLE_TOO_LONG);
        mvc.perform(post("/conversations").contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(java.util.Map.of("title", title))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errors[0].message").value(ConversationErrors.TITLE_TOO_LONG));
        assertThat(persistedConversations.count()).isZero();
    }

    @Test
    void rejectsInvalidMessagesBeforePersisting() throws Exception {
        Conversation created = create("Test", null);
        String id = created.getId().toString();
        mvc.perform(post("/conversations/{id}/messages", id).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(java.util.Map.of("message", "x".repeat(501)))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errors[0].message").value(ConversationErrors.MESSAGE_TOO_LONG));
        mvc.perform(put("/conversations/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Test\",\"messages\":[\" \"]}"))
                .andExpect(status().isUnprocessableEntity());
        assertThat(pipeline.send(new com.optimalleads.chat.application.query.conversation.GetConversationQuery(id)).get()
                .getMessages()).isEmpty();
        assertThat(outbox.count()).isEqualTo(1);
    }

    @Test
    void validatesTextLimitsAndOptionalSummaryThroughThePipeline() throws Exception {
        String title = "x".repeat(Conversation.TITLE_MAX_LENGTH);
        Conversation created = create(title, null);
        String id = created.getId().toString();
        mvc.perform(put("/conversations/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(java.util.Map.of(
                                "title", title, "summary", "s".repeat(Conversation.SUMMARY_MAX_LENGTH),
                                "messages", List.of("m".repeat(Conversation.MESSAGE_MAX_LENGTH))))))
                .andExpect(status().isOk());
        mvc.perform(put("/conversations/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(java.util.Map.of(
                                "title", title, "summary", "s".repeat(Conversation.SUMMARY_MAX_LENGTH + 1)))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errors[0].code").value("Size"))
                .andExpect(jsonPath("$.errors[0].message").value(ConversationErrors.SUMMARY_TOO_LONG));
        mvc.perform(put("/conversations/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Test\",\"messages\":[null]}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errors[0].code").value("NotBlank"))
                .andExpect(jsonPath("$.errors[0].message").value(ConversationErrors.MESSAGE_REQUIRED));
    }

    private Conversation create(String title, String correlationId) {
        return pipeline.send(new CreateConversationCommand(title, correlationId)).get();
    }

    @Test
    void pipelineReturnsValidationAndNotFoundErrorsWithoutWriting() {
        var invalid = pipeline.send(new CreateConversationCommand(" ", null));
        assertThat(invalid.isLeft()).isTrue();
        assertThat(invalid.getLeft()).singleElement().satisfies(error -> {
            assertThat(error.kind()).isEqualTo(AppError.Kind.VALIDATION);
            assertThat(error.field()).isEqualTo("title");
            assertThat(error.code()).isEqualTo("NotBlank");
        });

        var missing = pipeline.send(new DeleteConversationCommand(UUID.randomUUID().toString(), null));
        assertThat(missing.isLeft()).isTrue();
        assertThat(missing.getLeft()).singleElement().satisfies(error -> {
            assertThat(error.kind()).isEqualTo(AppError.Kind.NOT_FOUND);
            assertThat(error.code()).isEqualTo("conversation.not_found");
        });
        assertThat(persistedConversations.count()).isZero();
        assertThat(outbox.count()).isZero();
    }

    @Test
    void domainRejectsInvalidMutationsWithoutChangingState() {
        assertThatThrownBy(() -> Conversation.create(" ")).isInstanceOf(IllegalArgumentException.class)
                .hasMessage(ConversationErrors.TITLE_REQUIRED);
        Conversation conversation = Conversation.create("Original");
        conversation.append("valid");
        assertThatThrownBy(() -> conversation.append(" ")).isInstanceOf(IllegalArgumentException.class)
                .hasMessage(ConversationErrors.MESSAGE_REQUIRED);
        assertThatThrownBy(() -> conversation.update("Changed", null, List.of(" ")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(conversation.getTitle()).isEqualTo("Original");
        assertThat(conversation.getMessages()).containsExactly("valid");
    }
}
