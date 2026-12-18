package com.optimalleads.chat.domain.conversation.event;

import com.optimalleads.chat.domain.conversation.valueobject.ConversationId;
import java.time.Instant;
import java.util.UUID;

public record ConversationDeleted(UUID eventId, Instant occurredAt, ConversationId conversationId)
        implements ConversationEvent {
    public ConversationDeleted(ConversationId id) {
        this(UUID.randomUUID(), Instant.now(), id);
    }
}
