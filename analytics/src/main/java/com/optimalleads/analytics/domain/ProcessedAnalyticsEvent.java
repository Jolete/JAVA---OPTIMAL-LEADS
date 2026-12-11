package com.optimalleads.analytics.domain;

import com.optimalleads.core.domain.AggregateRoot;
import com.optimalleads.core.domain.AggregateRootId;
import java.util.Objects;

public final class ProcessedAnalyticsEvent extends AggregateRoot<ProcessedAnalyticsEvent.Id> {
    public record Id(String value) implements AggregateRootId<String> {
        public Id {
            Objects.requireNonNull(value, "value");
        }
    }

    public ProcessedAnalyticsEvent(Id id) {
        super(id);
    }
}
