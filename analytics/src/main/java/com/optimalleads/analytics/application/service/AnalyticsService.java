package com.optimalleads.analytics.application.service;

import com.optimalleads.core.application.UnitOfWork;
import com.optimalleads.core.application.Command;
import com.optimalleads.core.application.Query;
import com.optimalleads.core.application.RequestPipeline;
import com.optimalleads.core.messaging.EventEnvelope;
import com.optimalleads.core.application.port.AggregateRepository;
import com.optimalleads.analytics.domain.AnalyticsConversation;
import com.optimalleads.analytics.domain.AnalyticsLead;
import com.optimalleads.analytics.domain.ProcessedAnalyticsEvent;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Service;

@Service
public class AnalyticsService {
    public record Ingest(EventEnvelope event) implements Command<Void> {}
    public record Snapshot() implements Query<SnapshotResult> {}
    public record ConversationSnapshot(String id, String title, int messageCount) {}
    public record LeadSnapshot(String id, String name, String stage) {}
    public record SnapshotResult(String id, Map<String, ConversationSnapshot> conversations,
                                 Map<String, LeadSnapshot> leads) {}

    private final AggregateRepository<AnalyticsConversation, AnalyticsConversation.Id> conversations;
    private final AggregateRepository<AnalyticsLead, AnalyticsLead.Id> leads;
    private final AggregateRepository<ProcessedAnalyticsEvent, ProcessedAnalyticsEvent.Id> processed;
    private final UnitOfWork unitOfWork;
    private final RequestPipeline pipeline;

    public AnalyticsService(AggregateRepository<AnalyticsConversation, AnalyticsConversation.Id> conversations,
                            AggregateRepository<AnalyticsLead, AnalyticsLead.Id> leads,
                            AggregateRepository<ProcessedAnalyticsEvent, ProcessedAnalyticsEvent.Id> processed,
                            UnitOfWork unitOfWork, RequestPipeline pipeline) {
        this.conversations = conversations;
        this.leads = leads;
        this.processed = processed;
        this.unitOfWork = unitOfWork;
        this.pipeline = pipeline;
    }

    private String field(EventEnvelope event, String name) {
        Object value = event.payload().get(name);
        if (!(value instanceof String text) || text.isBlank()) {
            throw new IllegalArgumentException("Event field is missing: " + name);
        }
        return text;
    }

    public void ingest(EventEnvelope event) {
        Ingest command = new Ingest(event);
        pipeline.execute(command, () -> {
            if (event.eventId() == null || event.eventId().isBlank() || event.eventName() == null
                    || event.payload() == null) {
                throw new IllegalArgumentException("Invalid event envelope");
            }
            unitOfWork.execute(() -> {
                var eventId = new ProcessedAnalyticsEvent.Id(event.eventId());
                if (processed.findById(eventId).isPresent()) {
                    return null;
                }
                switch (event.eventName()) {
                    case "ConversationCreated" -> {
                        String id = field(event, "conversation_id");
                        String title = field(event, "title");
                        var conversationId = new AnalyticsConversation.Id(id);
                        var row = conversations.findById(conversationId)
                                .orElseGet(() -> new AnalyticsConversation(conversationId, title, 0));
                        conversations.save(new AnalyticsConversation(conversationId, title, row.messageCount()));
                    }
                    case "ConversationMessageAppended" -> {
                        String id = field(event, "conversation_id");
                        var conversationId = new AnalyticsConversation.Id(id);
                        var row = conversations.findById(conversationId)
                                .orElseGet(() -> new AnalyticsConversation(conversationId, "", 0));
                        conversations.save(new AnalyticsConversation(conversationId, row.title(), row.messageCount() + 1));
                    }
                    case "LeadCreated" -> {
                        String id = field(event, "lead_id");
                        String name = field(event, "name");
                        var leadId = new AnalyticsLead.Id(id);
                        var row = leads.findById(leadId).orElseGet(() -> new AnalyticsLead(leadId, name, "new"));
                        leads.save(new AnalyticsLead(leadId, name, row.stage()));
                    }
                    case "LeadStageChanged" -> {
                        String id = field(event, "lead_id");
                        var leadId = new AnalyticsLead.Id(id);
                        var row = leads.findById(leadId).orElseGet(() -> new AnalyticsLead(leadId, "", "new"));
                        leads.save(new AnalyticsLead(leadId, row.name(), field(event, "stage")));
                    }
                    default -> { }
                }
                processed.save(new ProcessedAnalyticsEvent(eventId));
                return null;
            });
            return null;
        });
    }

    public SnapshotResult snapshot() {
        return pipeline.execute(new Snapshot(), () -> {
            Map<String, ConversationSnapshot> chats = new LinkedHashMap<>();
            conversations.findAll().forEach(row -> chats.put(row.getId().value(),
                    new ConversationSnapshot(row.getId().value(), row.title(), row.messageCount())));
            Map<String, LeadSnapshot> leadRows = new LinkedHashMap<>();
            leads.findAll().forEach(row -> leadRows.put(row.getId().value(),
                    new LeadSnapshot(row.getId().value(), row.name(), row.stage())));
            return new SnapshotResult("optimalleads", chats, leadRows);
        });
    }
}
