package com.optimalleads.analytics.domain;

import com.optimalleads.core.domain.AggregateRoot;
import com.optimalleads.core.domain.AggregateRootId;
import java.util.Objects;

public final class AnalyticsConversation extends AggregateRoot<AnalyticsConversation.Id> {
    public record Id(String value) implements AggregateRootId<String> {
        public Id {
            Objects.requireNonNull(value, "value");
        }
    }

    private final String title;
    private final int messageCount;

    public AnalyticsConversation(Id id, String title, int messageCount) {
        super(id);
        this.title = title;
        this.messageCount = messageCount;
    }

    public String title() { return title; }
    public int messageCount() { return messageCount; }
}
