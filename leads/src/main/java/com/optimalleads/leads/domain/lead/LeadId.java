package com.optimalleads.leads.domain.lead;

import com.optimalleads.core.domain.AggregateRootId;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;

public record LeadId(UUID value) implements AggregateRootId<UUID> {
    public LeadId {
        if (value == null) {
            throw new IllegalArgumentException("Lead ID cannot be null");
        }
    }

    public static LeadId newId() {
        return new LeadId(UUID.randomUUID());
    }

    public static LeadId fromConversation(String conversationId) {
        UUID value = UUID.nameUUIDFromBytes(("conversation:" + conversationId).getBytes(StandardCharsets.UTF_8));
        return new LeadId(value);
    }

    public static LeadId parse(String value) {
        return new LeadId(UUID.fromString(value));
    }

    public static Optional<LeadId> tryParse(String value) {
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
