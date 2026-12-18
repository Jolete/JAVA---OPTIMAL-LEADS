package com.optimalleads.chat.domain.conversation.event;

import com.optimalleads.chat.domain.conversation.valueobject.ConversationId;
import com.optimalleads.core.domain.DomainEvent;

public sealed interface ConversationEvent extends DomainEvent
        permits ConversationCreated, ConversationMessageAppended, ConversationUpdated, ConversationDeleted {
    ConversationId conversationId();
}
