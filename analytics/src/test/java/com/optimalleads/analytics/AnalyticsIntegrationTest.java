package com.optimalleads.analytics;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import an.awesome.pipelinr.Pipeline;
import com.optimalleads.analytics.application.command.IngestAnalyticsEventCommand;
import com.optimalleads.analytics.application.query.AnalyticsSnapshot;
import com.optimalleads.analytics.application.query.GetAnalyticsSnapshotQuery;
import com.optimalleads.analytics.domain.AnalyticsConversation;
import com.optimalleads.analytics.domain.AnalyticsLead;
import com.optimalleads.analytics.domain.ProcessedAnalyticsEvent;
import com.optimalleads.core.application.AppError;
import com.optimalleads.core.application.port.AggregateRepository;
import com.optimalleads.core.messaging.EventEnvelope;
import io.vavr.control.Either;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:analytics;MODE=MSSQLServer;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=validate"
})
@AutoConfigureMockMvc
class AnalyticsIntegrationTest {
    @Autowired Pipeline pipeline;
    @Autowired AggregateRepository<AnalyticsConversation, AnalyticsConversation.Id> conversations;
    @Autowired AggregateRepository<AnalyticsLead, AnalyticsLead.Id> leads;
    @Autowired AggregateRepository<ProcessedAnalyticsEvent, ProcessedAnalyticsEvent.Id> processed;
    @Autowired MockMvc mvc;

    @BeforeEach
    void clear() {
        processed.deleteAll(processed.findAll());
        conversations.deleteAll(conversations.findAll());
        leads.deleteAll(leads.findAll());
    }

    @Test
    void duplicateMessageEventDoesNotIncrementTwice() {
        EventEnvelope created = EventEnvelope.domain("c1", "ConversationCreated", "flow",
                Map.of("conversation_id", "c1", "title", "Test"));
        EventEnvelope message = EventEnvelope.domain("c1", "ConversationMessageAppended", "flow",
                Map.of("conversation_id", "c1", "message", "Hola"));
        ingest(created);
        ingest(message);
        ingest(message);
        assertThat(conversations.findById(new AnalyticsConversation.Id("c1")).orElseThrow().messageCount())
                .isEqualTo(1);
    }

    @Test
    void laterCreationPreservesEarlierMessageCountAndLeadStage() {
        ingest(EventEnvelope.domain("late-conversation", "ConversationMessageAppended", "flow",
                Map.of("conversation_id", "late-conversation")));
        ingest(EventEnvelope.domain("late-conversation", "ConversationCreated", "flow",
                Map.of("conversation_id", "late-conversation", "title", "Later")));
        ingest(EventEnvelope.domain("late-lead", "LeadStageChanged", "flow",
                Map.of("lead_id", "late-lead", "stage", "qualified")));
        ingest(EventEnvelope.domain("late-lead", "LeadCreated", "flow",
                Map.of("lead_id", "late-lead", "name", "Later")));

        var snapshot = snapshot().get();
        assertThat(snapshot.conversations().get("late-conversation").messageCount()).isEqualTo(1);
        assertThat(snapshot.conversations().get("late-conversation").title()).isEqualTo("Later");
        assertThat(snapshot.leads().get("late-lead").stage()).isEqualTo("qualified");
        assertThat(snapshot.leads().get("late-lead").name()).isEqualTo("Later");
    }

    @Test
    void invalidEventCanBeRetriedWithSameId() {
        EventEnvelope invalid = EventEnvelope.domain("retry-conversation", "ConversationCreated", "flow",
                Map.of("conversation_id", "retry-conversation"));
        assertThat(ingest(invalid).isLeft()).isTrue();
        EventEnvelope corrected = new EventEnvelope(invalid.eventId(), invalid.aggregateId(), invalid.eventName(),
                invalid.eventKind(), invalid.correlationId(), invalid.causationId(), invalid.occurredAt(),
                Map.of("conversation_id", "retry-conversation", "title", "Retry"));
        ingest(corrected);
        assertThat(snapshot().get().conversations().get("retry-conversation").title()).isEqualTo("Retry");
    }

    @Test
    void httpContractsKeepEventAndSnapshotJsonShape() throws Exception {
        mvc.perform(post("/ingest").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "event_id": "event-1",
                                  "aggregate_id": "conversation-1",
                                  "event_name": "ConversationCreated",
                                  "event_kind": "domain",
                                  "correlation_id": "flow-1",
                                  "occurred_at": "2025-01-01T00:00:00Z",
                                  "payload": {"conversation_id": "conversation-1", "title": "Test"}
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ingested"));

        mvc.perform(get("/snapshot"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("optimalleads"))
                .andExpect(jsonPath("$['conversations']['conversation-1']['title']").value("Test"))
                .andExpect(jsonPath("$['conversations']['conversation-1']['message_count']").value(0))
                .andExpect(jsonPath("$.leads").isEmpty());

        mvc.perform(get("/outbox"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
        mvc.perform(post("/outbox/flush"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.published").value(0));
    }

    @Test
    void rejectsInvalidEnvelopeBeforeChangingProjections() {
        EventEnvelope event = new EventEnvelope("", "c1", "ConversationCreated", "domain", null,
                null, null, Map.of("conversation_id", "c1", "title", "Test"));
        assertThat(ingest(event).isLeft()).isTrue();
        assertThat(conversations.count()).isZero();
        assertThat(processed.count()).isZero();
    }

    @Test
    void mapsInvalidHttpEventsToTheSharedStructuredValidationResponse() throws Exception {
        mvc.perform(post("/ingest").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "event_id": "event-invalid",
                                  "aggregate_id": "conversation-invalid",
                                  "event_name": "ConversationCreated",
                                  "event_kind": "domain",
                                  "correlation_id": "flow-invalid",
                                  "occurred_at": "2025-01-01T00:00:00Z",
                                  "payload": {"conversation_id": "conversation-invalid"}
                                }
                                """))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").isNotEmpty())
                .andExpect(jsonPath("$.errors[0].code").isNotEmpty())
                .andExpect(jsonPath("$.errors[0].message").isNotEmpty());

        assertThat(conversations.count()).isZero();
        assertThat(processed.count()).isZero();
    }

    private Either<List<AppError>, Void> ingest(EventEnvelope event) {
        return pipeline.send(new IngestAnalyticsEventCommand(event));
    }

    private Either<List<AppError>, AnalyticsSnapshot> snapshot() {
        return pipeline.send(new GetAnalyticsSnapshotQuery());
    }
}
