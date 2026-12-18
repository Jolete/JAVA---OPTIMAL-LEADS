package com.optimalleads.analytics.application.command;

import an.awesome.pipelinr.Command;
import com.optimalleads.analytics.domain.AnalyticsConversation;
import com.optimalleads.analytics.domain.AnalyticsLead;
import com.optimalleads.analytics.domain.ProcessedAnalyticsEvent;
import com.optimalleads.core.application.AppError;
import com.optimalleads.core.application.port.UnitOfWork;
import com.optimalleads.core.application.port.AggregateRepository;
import com.optimalleads.core.messaging.EventEnvelope;
import io.vavr.control.Either;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class IngestAnalyticsEventHandler
        implements Command.Handler<IngestAnalyticsEventCommand, Either<List<AppError>, Void>> {
    private final AggregateRepository<AnalyticsConversation, AnalyticsConversation.Id> conversations;
    private final AggregateRepository<AnalyticsLead, AnalyticsLead.Id> leads;
    private final AggregateRepository<ProcessedAnalyticsEvent, ProcessedAnalyticsEvent.Id> processed;
    private final UnitOfWork unitOfWork;

    public IngestAnalyticsEventHandler(
            AggregateRepository<AnalyticsConversation, AnalyticsConversation.Id> conversations,
            AggregateRepository<AnalyticsLead, AnalyticsLead.Id> leads,
            AggregateRepository<ProcessedAnalyticsEvent, ProcessedAnalyticsEvent.Id> processed,
            UnitOfWork unitOfWork) {
        this.conversations = conversations;
        this.leads = leads;
        this.processed = processed;
        this.unitOfWork = unitOfWork;
    }

    @Override
    public Either<List<AppError>, Void> handle(IngestAnalyticsEventCommand command) {
        EventEnvelope event = command.event();
        return unitOfWork.executeResult(() -> {
            var eventId = new ProcessedAnalyticsEvent.Id(event.eventId());
            if (processed.findById(eventId).isPresent()) {
                return Either.right(null);
            }
            return apply(event).map(ignored -> {
                processed.save(new ProcessedAnalyticsEvent(eventId));
                return null;
            });
        });
    }

    private Either<List<AppError>, Boolean> apply(EventEnvelope event) {
        return switch (event.eventName()) {
            case "ConversationCreated" -> requiredText(event, "conversation_id").flatMap(id ->
                    requiredText(event, "title").map(title -> {
                        var conversationId = new AnalyticsConversation.Id(id);
                        var row = conversations.findById(conversationId)
                                .orElseGet(() -> new AnalyticsConversation(conversationId, title, 0));
                        conversations.save(new AnalyticsConversation(conversationId, title, row.messageCount()));
                        return true;
                    }));
            case "ConversationMessageAppended" -> requiredText(event, "conversation_id").map(id -> {
                var conversationId = new AnalyticsConversation.Id(id);
                var row = conversations.findById(conversationId)
                        .orElseGet(() -> new AnalyticsConversation(conversationId, "", 0));
                conversations.save(new AnalyticsConversation(conversationId, row.title(), row.messageCount() + 1));
                return true;
            });
            case "LeadCreated" -> requiredText(event, "lead_id").flatMap(id ->
                    requiredText(event, "name").map(name -> {
                        var leadId = new AnalyticsLead.Id(id);
                        var row = leads.findById(leadId).orElseGet(() -> new AnalyticsLead(leadId, name, "new"));
                        leads.save(new AnalyticsLead(leadId, name, row.stage()));
                        return true;
                    }));
            case "LeadStageChanged" -> requiredText(event, "lead_id").flatMap(id ->
                    requiredText(event, "stage").map(stage -> {
                        var leadId = new AnalyticsLead.Id(id);
                        var row = leads.findById(leadId).orElseGet(() -> new AnalyticsLead(leadId, "", "new"));
                        leads.save(new AnalyticsLead(leadId, row.name(), stage));
                        return true;
                    }));
            default -> Either.right(false);
        };
    }

    private Either<List<AppError>, String> requiredText(EventEnvelope event, String name) {
        Object value = event.payload().get(name);
        if (value instanceof String text && !text.isBlank()) {
            return Either.right(text);
        }
        return Either.left(List.of(new AppError(AppError.Kind.VALIDATION, "NotBlank",
                "Event field is required", "payload." + name)));
    }
}
