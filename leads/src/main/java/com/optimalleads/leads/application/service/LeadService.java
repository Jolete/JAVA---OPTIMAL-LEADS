package com.optimalleads.leads.application.service;

import com.optimalleads.core.application.AppError;
import com.optimalleads.core.application.Command;
import com.optimalleads.core.application.Query;
import com.optimalleads.core.application.RequestPipeline;
import com.optimalleads.core.application.UnitOfWork;
import com.optimalleads.core.application.port.AggregateRepository;
import com.optimalleads.core.application.query.QuerySpecification;
import com.optimalleads.core.messaging.EventEnvelope;
import com.optimalleads.core.messaging.Outbox;
import com.optimalleads.leads.domain.lead.Lead;
import com.optimalleads.leads.domain.lead.LeadId;
import io.vavr.control.Either;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class LeadService {
    public record Create(String name, String correlationId, String conversationId) implements Command<Lead> {}
    public record ChangeStage(@NotBlank String id, @NotBlank String stage, String correlationId)
            implements Command<Lead> {}
    public record Update(@NotBlank String id, String name, String stage, List<String> notes, String correlationId)
            implements Command<Lead> {}
    public record Delete(@NotBlank String id, String correlationId) implements Command<Void> {}
    public record Get(@NotBlank String id) implements Query<Lead> {}
    public record Find(@NotBlank String id) implements Query<Either<List<AppError>, Lead>> {}
    public record ListLeads(String name, String stage) implements Query<List<Lead>> {}

    private final AggregateRepository<Lead, LeadId> leads;
    private final Outbox outbox;
    private final UnitOfWork unitOfWork;
    private final RequestPipeline pipeline;

    public LeadService(AggregateRepository<Lead, LeadId> leads, Outbox outbox, UnitOfWork unitOfWork,
                       RequestPipeline pipeline) {
        this.leads = leads;
        this.outbox = outbox;
        this.unitOfWork = unitOfWork;
        this.pipeline = pipeline;
    }

    public Lead create(String name, String correlationId, String conversationId) {
        Create command = new Create(name, correlationId, conversationId);
        return pipeline.execute(command, () -> unitOfWork.execute(() -> {
            if (conversationId != null) {
                var existing = leads.findById(LeadId.fromConversation(conversationId));
                if (existing.isPresent()) {
                    return existing.get();
                }
            }
            Lead lead = leads.save(new Lead(name, conversationId));
            String leadId = lead.getId().toString();
            outbox.add(EventEnvelope.domain(leadId, "LeadCreated", correlationId,
                    Map.of("lead_id", leadId, "name", lead.getName())));
            return lead;
        }));
    }

    public Lead changeStage(String id, String stage, String correlationId) {
        ChangeStage command = new ChangeStage(id, stage, correlationId);
        return pipeline.execute(command, () -> unitOfWork.execute(() -> {
            Lead lead = requireLead(id);
            lead.changeStage(stage);
            lead = leads.save(lead);
            String leadId = lead.getId().toString();
            outbox.add(EventEnvelope.domain(leadId, "LeadStageChanged", correlationId,
                    Map.of("lead_id", leadId, "stage", lead.getStage())));
            return lead;
        }));
    }

    public Lead update(String id, String name, String stage, List<String> notes, String correlationId) {
        Update command = new Update(id, name, stage, notes, correlationId);
        return pipeline.execute(command, () -> unitOfWork.execute(() -> {
            Lead lead = requireLead(id);
            lead.update(name, stage, notes);
            lead = leads.save(lead);
            String leadId = lead.getId().toString();
            outbox.add(EventEnvelope.domain(leadId, "LeadUpdated", correlationId, Map.of(
                    "lead_id", leadId, "name", lead.getName(), "stage", lead.getStage(), "notes", lead.getNotes())));
            return lead;
        }));
    }

    public Lead get(String id) {
        return pipeline.execute(new Get(id), () -> requireLead(id));
    }

    private Lead requireLead(String id) {
        return LeadId.tryParse(id).flatMap(leadId -> leads.firstOrDefault(QuerySpecification.byId(leadId)))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Lead not found"));
    }

    public Either<List<AppError>, Lead> find(String id) {
        return pipeline.execute(new Find(id), () -> LeadId.tryParse(id).flatMap(leads::findById)
                .<Either<List<AppError>, Lead>>map(Either::right)
                .orElseGet(() -> Either.left(List.of(AppError.notFound("lead.not_found", "Lead not found")))));
    }

    public List<Lead> list(String name, String stage) {
        return pipeline.execute(new ListLeads(name, stage), () -> {
            boolean hasName = name != null && !name.isBlank();
            boolean hasStage = stage != null && !stage.isBlank();
            if (hasName && hasStage) {
                return leads.findAll(QuerySpecification.<Lead>containsIgnoreCase("name", name.trim())
                        .and(QuerySpecification.equal("stage", stage.trim().toLowerCase(Locale.ROOT))));
            }
            if (hasName) {
                return leads.findAll(QuerySpecification.containsIgnoreCase("name", name.trim()));
            }
            if (hasStage) {
                return leads.findAll(QuerySpecification.equal("stage", stage.trim().toLowerCase(Locale.ROOT)));
            }
            return leads.findAll();
        });
    }

    public void delete(String id, String correlationId) {
        Delete command = new Delete(id, correlationId);
        pipeline.execute(command, () -> unitOfWork.execute(() -> {
            Lead lead = requireLead(id);
            leads.delete(lead);
            String leadId = lead.getId().toString();
            outbox.add(EventEnvelope.domain(leadId, "LeadDeleted", correlationId, Map.of("lead_id", leadId)));
            return null;
        }));
    }
}
