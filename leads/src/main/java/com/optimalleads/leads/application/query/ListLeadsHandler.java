package com.optimalleads.leads.application.query;

import an.awesome.pipelinr.Command;
import com.optimalleads.core.application.AppError;
import com.optimalleads.core.application.port.AggregateRepository;
import com.optimalleads.core.application.query.QuerySpecification;
import com.optimalleads.leads.domain.lead.Lead;
import com.optimalleads.leads.domain.lead.LeadId;
import io.vavr.control.Either;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Component;

@Component
public class ListLeadsHandler
        implements Command.Handler<ListLeadsQuery, Either<List<AppError>, List<Lead>>> {
    private final AggregateRepository<Lead, LeadId> leads;

    public ListLeadsHandler(AggregateRepository<Lead, LeadId> leads) {
        this.leads = leads;
    }

    @Override
    public Either<List<AppError>, List<Lead>> handle(ListLeadsQuery query) {
        String name = query.name();
        String stage = query.stage();
        boolean hasName = name != null && !name.isBlank();
        boolean hasStage = stage != null && !stage.isBlank();
        if (hasName && hasStage) {
            return Either.right(leads.findAll(QuerySpecification.<Lead>containsIgnoreCase("name", name.trim())
                    .and(QuerySpecification.equal("stage", stage.trim().toLowerCase(Locale.ROOT)))));
        }
        if (hasName) {
            return Either.right(leads.findAll(QuerySpecification.containsIgnoreCase("name", name.trim())));
        }
        if (hasStage) {
            return Either.right(leads.findAll(QuerySpecification.equal("stage", stage.trim().toLowerCase(Locale.ROOT))));
        }
        return Either.right(leads.findAll());
    }
}
