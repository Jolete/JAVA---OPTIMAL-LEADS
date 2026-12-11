package com.optimalleads.chat.presentation.http.mapper;

import com.optimalleads.chat.domain.conversation.Conversation;
import com.optimalleads.chat.domain.conversation.ConversationId;
import com.optimalleads.chat.application.service.ChatService;
import com.optimalleads.chat.presentation.http.dto.request.CreateRequest;
import com.optimalleads.chat.presentation.http.dto.response.ConversationResponse;
import com.optimalleads.core.mapping.MappingConfig;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(config = MappingConfig.class)
public interface ConversationMapper {
    ChatService.Create toCommand(CreateRequest request);

    @Mapping(target = "conversationId", source = "id")
    ConversationResponse toResponse(Conversation conversation);

    default String map(ConversationId id) {
        return id == null ? null : id.toString();
    }
}
