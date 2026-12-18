package com.optimalleads.chat.domain.conversation.event;

import com.optimalleads.chat.domain.conversation.valueobject.ConversationId;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ConversationUpdated(UUID eventId, Instant occurredAt, ConversationId conversationId, String title,
                                  String summary, List<String> messages) implements ConversationEvent {
    public ConversationUpdated {
        messages = List.copyOf(messages);
    }

    public ConversationUpdated(ConversationId id, String title, String summary, List<String> messages) {
        this(UUID.randomUUID(), Instant.now(), id, title, summary, messages);
    }
}
