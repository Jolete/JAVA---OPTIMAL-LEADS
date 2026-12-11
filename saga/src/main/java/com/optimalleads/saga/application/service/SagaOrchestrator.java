package com.optimalleads.saga.application.service;

import com.optimalleads.core.application.Command;
import com.optimalleads.core.application.RequestPipeline;
import com.optimalleads.core.application.UnitOfWork;
import com.optimalleads.core.messaging.EventEnvelope;
import com.optimalleads.saga.application.port.SagaGateway;
import com.optimalleads.core.application.port.AggregateRepository;
import com.optimalleads.saga.domain.SagaProgress;
import org.springframework.stereotype.Service;

@Service
public class SagaOrchestrator {
    public record Handle(EventEnvelope event) implements Command<Void> {}

    private final AggregateRepository<SagaProgress, SagaProgress.Id> events;
    private final UnitOfWork unitOfWork;
    private final SagaGateway gateway;
    private final RequestPipeline pipeline;

    public SagaOrchestrator(AggregateRepository<SagaProgress, SagaProgress.Id> events, UnitOfWork unitOfWork, SagaGateway gateway,
                            RequestPipeline pipeline) {
        this.events = events;
        this.unitOfWork = unitOfWork;
        this.gateway = gateway;
        this.pipeline = pipeline;
    }

    public void handle(EventEnvelope event) {
        Handle command = new Handle(event);
        pipeline.execute(command, () -> {
            if (event.eventId() == null || event.eventId().isBlank() || event.eventName() == null
                    || event.correlationId() == null || event.correlationId().isBlank() || event.payload() == null) {
                throw new IllegalArgumentException("Invalid saga event");
            }
            if (events.findById(new SagaProgress.Id(event.eventId())).map(SagaProgress::isCompleted).orElse(false)) {
                return null;
            }
            record(event, "received", null);
            try {
                if (event.eventName().equals("ConversationCreated")
                        || event.eventName().equals("ConversationMessageAppended")
                        || event.eventName().equals("LeadCreated")
                        || event.eventName().equals("LeadStageChanged")) {
                    gateway.ingest(event);
                    record(event, "analytics_ingested", null);
                }
                if (event.eventName().equals("ConversationCreated")) {
                    Object title = event.payload().get("title");
                    Object conversationId = event.payload().get("conversation_id");
                    if (!(title instanceof String titleText) || !(conversationId instanceof String conversationIdText)) {
                        throw new IllegalArgumentException("ConversationCreated is missing title or conversation_id");
                    }
                    record(event, "lead_requested", null);
                    gateway.createLead(conversationIdText, titleText, event.correlationId());
                }
                record(event, "completed", null);
            } catch (RuntimeException exception) {
                record(event, "failed", exception.toString());
                throw exception;
            }
            return null;
        });
    }

    private void record(EventEnvelope event, String status, String error) {
        unitOfWork.execute(() -> {
            var id = new SagaProgress.Id(event.eventId());
            var progress = events.findById(id).orElseGet(
                    () -> new SagaProgress(id, event.eventName(), event.correlationId(), "received", null));
            events.save(progress.withStatus(status, error));
            return null;
        });
    }
}
