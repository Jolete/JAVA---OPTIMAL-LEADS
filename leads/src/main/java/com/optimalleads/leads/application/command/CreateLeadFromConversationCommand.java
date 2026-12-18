package com.optimalleads.leads.application.command;

import com.optimalleads.core.application.ResultCommand;
import com.optimalleads.leads.domain.lead.Lead;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateLeadFromConversationCommand(@NotBlank String conversationId,
                                                @NotBlank @Size(max = 100) String title,
                                                @Size(max = 100) String correlationId)
        implements ResultCommand<Lead> {
}
