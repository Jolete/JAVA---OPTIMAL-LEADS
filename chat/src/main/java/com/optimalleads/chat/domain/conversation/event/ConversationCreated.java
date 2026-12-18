package com.optimalleads.chat.domain.conversation.event;

import com.optimalleads.chat.domain.conversation.valueobject.ConversationId;
import java.time.Instant;
import java.util.UUID;

public record ConversationCreated(UUID eventId, Instant occurredAt, ConversationId conversationId, String title)
        implements ConversationEvent {
    public ConversationCreated(ConversationId id, String title) {
        this(UUID.randomUUID(), Instant.now(), id, title);
    }
}
