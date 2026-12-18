package com.optimalleads.analytics.domain;

import com.optimalleads.core.domain.AggregateRoot;
import com.optimalleads.core.domain.AggregateRootId;
import java.util.Objects;

public final class AnalyticsConversation extends AggregateRoot<AnalyticsConversation.Id> {
    public record Id(String value) implements AggregateRootId<String> {
        public Id {
            Objects.requireNonNull(value, "value");
            if (value.isBlank()) {
                throw new IllegalArgumentException("Conversation ID cannot be blank");
            }
        }
    }

    private final String title;
    private final int messageCount;

    public AnalyticsConversation(Id id, String title, int messageCount) {
        super(id);
        this.title = Objects.requireNonNull(title, "title");
        if (messageCount < 0) {
            throw new IllegalArgumentException("Message count cannot be negative");
        }
        this.messageCount = messageCount;
    }

    public String title() { return title; }
    public int messageCount() { return messageCount; }
}
