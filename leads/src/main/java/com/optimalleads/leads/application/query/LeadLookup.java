package com.optimalleads.leads.application.query;

import com.optimalleads.core.application.AppError;
import com.optimalleads.core.application.port.AggregateRepository;
import com.optimalleads.leads.domain.lead.Lead;
import com.optimalleads.leads.domain.lead.LeadId;
import io.vavr.control.Either;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class LeadLookup {
    private final AggregateRepository<Lead, LeadId> leads;

    public LeadLookup(AggregateRepository<Lead, LeadId> leads) {
        this.leads = leads;
    }

    public Either<List<AppError>, Lead> find(String id) {
        return LeadId.tryParse(id).flatMap(leads::findById)
                .<Either<List<AppError>, Lead>>map(Either::right)
                .orElseGet(() -> Either.left(List.of(AppError.notFound("lead.not_found", "Lead not found"))));
    }
}
