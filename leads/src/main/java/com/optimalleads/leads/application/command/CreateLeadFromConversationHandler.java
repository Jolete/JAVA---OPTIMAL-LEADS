package com.optimalleads.leads.application.command;

import an.awesome.pipelinr.Command;
import com.optimalleads.core.application.AppError;
import com.optimalleads.core.application.port.UnitOfWork;
import com.optimalleads.core.application.port.AggregateRepository;
import com.optimalleads.core.application.port.EventOutbox;
import com.optimalleads.core.messaging.EventEnvelope;
import com.optimalleads.leads.domain.lead.Lead;
import com.optimalleads.leads.domain.lead.LeadId;
import io.vavr.control.Either;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class CreateLeadFromConversationHandler
        implements Command.Handler<CreateLeadFromConversationCommand, Either<List<AppError>, Lead>> {
    private final AggregateRepository<Lead, LeadId> leads;
    private final EventOutbox outbox;
    private final UnitOfWork unitOfWork;

    public CreateLeadFromConversationHandler(
            AggregateRepository<Lead, LeadId> leads, EventOutbox outbox, UnitOfWork unitOfWork) {
        this.leads = leads;
        this.outbox = outbox;
        this.unitOfWork = unitOfWork;
    }

    @Override
    public Either<List<AppError>, Lead> handle(CreateLeadFromConversationCommand command) {
        return unitOfWork.executeResult(() -> {
            var existing = leads.findById(LeadId.fromConversation(command.conversationId()));
            if (existing.isPresent()) {
                return Either.right(existing.get());
            }
            Lead lead = leads.save(new Lead(
                    "Lead from conversation: " + command.title().trim(), command.conversationId()));
            String leadId = lead.getId().toString();
            outbox.add(EventEnvelope.domain(leadId, "LeadCreated", command.correlationId(),
                    Map.of("lead_id", leadId, "name", lead.getName())));
            return Either.right(lead);
        });
    }
}
