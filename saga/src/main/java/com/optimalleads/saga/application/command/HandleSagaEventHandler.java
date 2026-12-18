package com.optimalleads.saga.application.command;

import an.awesome.pipelinr.Command;
import com.optimalleads.core.application.AppError;
import com.optimalleads.core.application.port.UnitOfWork;
import com.optimalleads.core.application.port.AggregateRepository;
import com.optimalleads.core.messaging.EventEnvelope;
import com.optimalleads.saga.application.port.SagaGateway;
import com.optimalleads.saga.domain.SagaProgress;
import io.vavr.control.Either;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class HandleSagaEventHandler
        implements Command.Handler<HandleSagaEventCommand, Either<List<AppError>, Void>> {
    private final AggregateRepository<SagaProgress, SagaProgress.Id> events;
    private final UnitOfWork unitOfWork;
    private final SagaGateway gateway;

    public HandleSagaEventHandler(AggregateRepository<SagaProgress, SagaProgress.Id> events,
                                  UnitOfWork unitOfWork, SagaGateway gateway) {
        this.events = events;
        this.unitOfWork = unitOfWork;
        this.gateway = gateway;
    }

    @Override
    public Either<List<AppError>, Void> handle(HandleSagaEventCommand command) {
        return handleValid(command.event());
    }

    private Either<List<AppError>, Void> handleValid(EventEnvelope event) {
        if (events.findById(new SagaProgress.Id(event.eventId())).map(SagaProgress::isCompleted).orElse(false)) {
            return Either.right(null);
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
                String title = (String) event.payload().get("title");
                String conversationId = (String) event.payload().get("conversation_id");
                record(event, "lead_requested", null);
                gateway.createLead(conversationId, title, event.correlationId());
            }
            record(event, "completed", null);
        } catch (RuntimeException exception) {
            record(event, "failed", exception.toString());
            throw exception;
        }
        return Either.right(null);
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
