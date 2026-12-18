package com.optimalleads.analytics.domain;

import com.optimalleads.core.domain.AggregateRoot;
import com.optimalleads.core.domain.AggregateRootId;
import java.util.Objects;

public final class ProcessedAnalyticsEvent extends AggregateRoot<ProcessedAnalyticsEvent.Id> {
    public record Id(String value) implements AggregateRootId<String> {
        public Id {
            Objects.requireNonNull(value, "value");
            if (value.isBlank()) {
                throw new IllegalArgumentException("Event ID cannot be blank");
            }
        }
    }

    public ProcessedAnalyticsEvent(Id id) {
        super(id);
    }
}
