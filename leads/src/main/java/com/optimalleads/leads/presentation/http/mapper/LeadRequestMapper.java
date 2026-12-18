package com.optimalleads.leads.presentation.http.mapper;

import com.optimalleads.leads.application.command.ChangeLeadStageCommand;
import com.optimalleads.leads.application.command.CreateLeadCommand;
import com.optimalleads.leads.application.command.CreateLeadFromConversationCommand;
import com.optimalleads.leads.application.command.DeleteLeadCommand;
import com.optimalleads.leads.application.command.UpdateLeadCommand;
import com.optimalleads.leads.application.query.GetLeadQuery;
import com.optimalleads.leads.application.query.ListLeadsQuery;
import com.optimalleads.leads.presentation.http.dto.request.CreateRequest;
import com.optimalleads.leads.presentation.http.dto.request.InternalRequest;
import com.optimalleads.leads.presentation.http.dto.request.StageRequest;
import com.optimalleads.leads.presentation.http.dto.request.UpdateRequest;
import org.springframework.stereotype.Component;

@Component
public class LeadRequestMapper {
    public CreateLeadCommand toCommand(CreateRequest request) {
        return new CreateLeadCommand(request.name(), request.correlationId(), null);
    }

    public CreateLeadFromConversationCommand toCommand(InternalRequest request) {
        return new CreateLeadFromConversationCommand(
                request.conversationId(), request.title(), request.correlationId());
    }

    public ChangeLeadStageCommand toCommand(String id, StageRequest request) {
        return new ChangeLeadStageCommand(id, request.stage(), request.correlationId());
    }

    public UpdateLeadCommand toCommand(String id, UpdateRequest request) {
        return new UpdateLeadCommand(id, request.name(), request.stage(), request.notes(), request.correlationId());
    }

    public GetLeadQuery toGetQuery(String id) {
        return new GetLeadQuery(id);
    }

    public ListLeadsQuery toListQuery(String name, String stage) {
        return new ListLeadsQuery(name, stage);
    }

    public DeleteLeadCommand toDeleteCommand(String id, String correlationId) {
        return new DeleteLeadCommand(id, correlationId);
    }
}
