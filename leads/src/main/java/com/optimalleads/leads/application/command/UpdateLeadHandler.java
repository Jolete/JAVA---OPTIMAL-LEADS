package com.optimalleads.leads.application.command;

import an.awesome.pipelinr.Command;
import com.optimalleads.core.application.AppError;
import com.optimalleads.core.application.port.UnitOfWork;
import com.optimalleads.core.application.port.AggregateRepository;
import com.optimalleads.core.application.port.EventOutbox;
import com.optimalleads.core.messaging.EventEnvelope;
import com.optimalleads.leads.application.query.LeadLookup;
import com.optimalleads.leads.domain.lead.Lead;
import com.optimalleads.leads.domain.lead.LeadId;
import io.vavr.control.Either;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class UpdateLeadHandler implements Command.Handler<UpdateLeadCommand, Either<List<AppError>, Lead>> {
    private final AggregateRepository<Lead, LeadId> leads;
    private final EventOutbox outbox;
    private final LeadLookup lookup;
    private final UnitOfWork unitOfWork;

    public UpdateLeadHandler(AggregateRepository<Lead, LeadId> leads, EventOutbox outbox, LeadLookup lookup,
                             UnitOfWork unitOfWork) {
        this.leads = leads;
        this.outbox = outbox;
        this.lookup = lookup;
        this.unitOfWork = unitOfWork;
    }

    @Override
    public Either<List<AppError>, Lead> handle(UpdateLeadCommand command) {
        return unitOfWork.executeResult(() -> lookup.find(command.id()).flatMap(lead -> {
            boolean generatedNameUnchanged = lead.getConversationId() != null
                    && lead.getName().equals(command.name());
            if (command.name().trim().length() > 100 && !generatedNameUnchanged) {
                return Either.left(List.of(new AppError(AppError.Kind.VALIDATION, "Size",
                        "Lead name cannot exceed 100 characters", "name")));
            }
            lead.update(command.name(), command.stage(), command.notes());
            Lead saved = leads.save(lead);
            String leadId = saved.getId().toString();
            outbox.add(EventEnvelope.domain(leadId, "LeadUpdated", command.correlationId(), Map.of(
                    "lead_id", leadId, "name", saved.getName(), "stage", saved.getStage(),
                    "notes", saved.getNotes())));
            return Either.right(saved);
        }));
    }
}
