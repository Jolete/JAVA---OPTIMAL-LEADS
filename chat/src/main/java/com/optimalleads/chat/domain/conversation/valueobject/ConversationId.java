package com.optimalleads.chat.domain.conversation.valueobject;

import com.optimalleads.core.domain.AggregateRootId;
import com.optimalleads.core.domain.Identifiers;
import java.util.UUID;

public record ConversationId(UUID value) implements AggregateRootId<UUID> {
    public ConversationId {
        Identifiers.requireNonEmpty(value);
    }

    public static ConversationId newId() {
        return new ConversationId(UUID.randomUUID());
    }

    public static ConversationId parse(String value) {
        return new ConversationId(Identifiers.parseUuid(value));
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
