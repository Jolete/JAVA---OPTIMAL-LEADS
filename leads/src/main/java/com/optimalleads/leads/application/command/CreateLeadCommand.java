package com.optimalleads.leads.application.command;

import com.optimalleads.core.application.ResultCommand;
import com.optimalleads.leads.domain.lead.Lead;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateLeadCommand(@NotBlank @Size(max = 100) String name, @Size(max = 100) String correlationId,
                                String conversationId) implements ResultCommand<Lead> {
}
