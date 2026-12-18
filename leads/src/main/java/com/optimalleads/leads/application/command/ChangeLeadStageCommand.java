package com.optimalleads.leads.application.command;

import com.optimalleads.core.application.ResultCommand;
import com.optimalleads.core.application.validation.RequiredUuid;
import com.optimalleads.leads.domain.lead.Lead;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ChangeLeadStageCommand(@RequiredUuid String id,
                                     @NotBlank @Pattern(regexp = "(?i)\\s*(new|contacted|qualified|closed_won|closed_lost)\\s*")
                                     String stage,
                                     @Size(max = 100) String correlationId) implements ResultCommand<Lead> {
}
