package com.optimalleads.leads.application.query;

import an.awesome.pipelinr.Command;
import com.optimalleads.core.application.AppError;
import com.optimalleads.leads.application.query.LeadLookup;
import com.optimalleads.leads.domain.lead.Lead;
import io.vavr.control.Either;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class GetLeadHandler implements Command.Handler<GetLeadQuery, Either<List<AppError>, Lead>> {
    private final LeadLookup lookup;

    public GetLeadHandler(LeadLookup lookup) {
        this.lookup = lookup;
    }

    @Override
    public Either<List<AppError>, Lead> handle(GetLeadQuery query) {
        return lookup.find(query.id());
    }
}
