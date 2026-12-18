package com.optimalleads.chat.application.query.conversation;

import com.optimalleads.chat.domain.conversation.Conversation;
import com.optimalleads.core.application.ResultQuery;
import com.optimalleads.core.application.validation.RequiredUuid;

public record GetConversationQuery(@RequiredUuid String conversationId) implements ResultQuery<Conversation> {
}
