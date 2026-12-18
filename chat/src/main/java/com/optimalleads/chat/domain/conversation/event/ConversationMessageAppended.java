package com.optimalleads.chat.domain.conversation.event;

import com.optimalleads.chat.domain.conversation.valueobject.ConversationId;
import java.time.Instant;
import java.util.UUID;

public record ConversationMessageAppended(UUID eventId, Instant occurredAt, ConversationId conversationId,
                                          String message) implements ConversationEvent {
    public ConversationMessageAppended(ConversationId id, String message) {
        this(UUID.randomUUID(), Instant.now(), id, message);
    }
}
