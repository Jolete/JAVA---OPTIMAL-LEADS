package com.optimalleads.chat.presentation.http.mapper;

import com.optimalleads.chat.application.command.conversation.AppendConversationMessageCommand;
import com.optimalleads.chat.application.command.conversation.CreateConversationCommand;
import com.optimalleads.chat.application.command.conversation.DeleteConversationCommand;
import com.optimalleads.chat.application.command.conversation.UpdateConversationCommand;
import com.optimalleads.chat.application.query.conversation.GetConversationQuery;
import com.optimalleads.chat.application.query.conversation.ListConversationsQuery;
import com.optimalleads.chat.application.query.conversation.PageConversationsQuery;
import com.optimalleads.chat.presentation.http.dto.request.CreateRequest;
import com.optimalleads.chat.presentation.http.dto.request.MessageRequest;
import com.optimalleads.chat.presentation.http.dto.request.UpdateRequest;
import com.optimalleads.core.mapping.MappingConfig;
import org.mapstruct.Mapper;

@Mapper(config = MappingConfig.class)
public interface ConversationRequestMapper {
    CreateConversationCommand toCommand(CreateRequest request);

    default AppendConversationMessageCommand toAppendCommand(String id, MessageRequest request) {
        return new AppendConversationMessageCommand(id, request.message(), request.correlationId());
    }

    default UpdateConversationCommand toUpdateCommand(String id, UpdateRequest request) {
        return new UpdateConversationCommand(id, request.title(), request.summary(), request.messages(),
                request.correlationId());
    }

    default DeleteConversationCommand toDeleteCommand(String id, String correlationId) {
        return new DeleteConversationCommand(id, correlationId);
    }

    default GetConversationQuery toGetQuery(String id) {
        return new GetConversationQuery(id);
    }

    default ListConversationsQuery toListQuery() {
        return new ListConversationsQuery();
    }

    default PageConversationsQuery toPageQuery(int page, int size, String sort, String direction) {
        return new PageConversationsQuery(page, size, sort, direction);
    }
}
