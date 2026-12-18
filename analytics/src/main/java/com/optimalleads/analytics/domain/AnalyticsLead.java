package com.optimalleads.analytics.domain;

import com.optimalleads.core.domain.AggregateRoot;
import com.optimalleads.core.domain.AggregateRootId;
import java.util.Objects;

public final class AnalyticsLead extends AggregateRoot<AnalyticsLead.Id> {
    public record Id(String value) implements AggregateRootId<String> {
        public Id {
            Objects.requireNonNull(value, "value");
            if (value.isBlank()) {
                throw new IllegalArgumentException("Lead ID cannot be blank");
            }
        }
    }

    private final String name;
    private final String stage;

    public AnalyticsLead(Id id, String name, String stage) {
        super(id);
        this.name = Objects.requireNonNull(name, "name");
        if (stage == null || stage.isBlank()) {
            throw new IllegalArgumentException("Lead stage cannot be blank");
        }
        this.stage = stage;
    }

    public String name() { return name; }
    public String stage() { return stage; }
}
