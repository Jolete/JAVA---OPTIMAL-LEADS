package com.optimalleads.leads.application.command;

import com.optimalleads.core.application.ResultCommand;
import com.optimalleads.core.application.validation.RequiredUuid;
import jakarta.validation.constraints.Size;

public record DeleteLeadCommand(@RequiredUuid String id, @Size(max = 100) String correlationId)
        implements ResultCommand<Void> {
}
