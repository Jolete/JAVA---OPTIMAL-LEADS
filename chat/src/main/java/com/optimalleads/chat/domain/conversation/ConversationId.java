package com.optimalleads.chat.domain.conversation;

import com.optimalleads.core.domain.AggregateRootId;
import java.util.Optional;
import java.util.UUID;

public record ConversationId(UUID value) implements AggregateRootId<UUID> {
    public ConversationId {
        if (value == null) {
            throw new IllegalArgumentException("Conversation ID cannot be null");
        }
    }

    public static ConversationId newId() {
        return new ConversationId(UUID.randomUUID());
    }

    public static ConversationId parse(String value) {
        return new ConversationId(UUID.fromString(value));
    }

    public static Optional<ConversationId> tryParse(String value) {
        if (value == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(parse(value));
        } catch (IllegalArgumentException exception) {
            return Optional.empty();
        }
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
