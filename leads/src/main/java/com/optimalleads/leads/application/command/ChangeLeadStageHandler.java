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
public class ChangeLeadStageHandler
        implements Command.Handler<ChangeLeadStageCommand, Either<List<AppError>, Lead>> {
    private final AggregateRepository<Lead, LeadId> leads;
    private final EventOutbox outbox;
    private final LeadLookup lookup;
    private final UnitOfWork unitOfWork;

    public ChangeLeadStageHandler(AggregateRepository<Lead, LeadId> leads, EventOutbox outbox, LeadLookup lookup,
                                  UnitOfWork unitOfWork) {
        this.leads = leads;
        this.outbox = outbox;
        this.lookup = lookup;
        this.unitOfWork = unitOfWork;
    }

    @Override
    public Either<List<AppError>, Lead> handle(ChangeLeadStageCommand command) {
        return unitOfWork.executeResult(() -> lookup.find(command.id()).map(lead -> {
            lead.changeStage(command.stage());
            Lead saved = leads.save(lead);
            String leadId = saved.getId().toString();
            outbox.add(EventEnvelope.domain(leadId, "LeadStageChanged", command.correlationId(),
                    Map.of("lead_id", leadId, "stage", saved.getStage())));
            return saved;
        }));
    }
}
