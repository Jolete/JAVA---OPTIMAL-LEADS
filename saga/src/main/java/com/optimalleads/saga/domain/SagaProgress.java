package com.optimalleads.saga.domain;

import com.optimalleads.core.domain.AggregateRoot;
import com.optimalleads.core.domain.AggregateRootId;
import java.util.Objects;

public final class SagaProgress extends AggregateRoot<SagaProgress.Id> {
    public record Id(String value) implements AggregateRootId<String> {
        public Id {
            Objects.requireNonNull(value, "value");
            if (value.isBlank()) {
                throw new IllegalArgumentException("Event ID cannot be blank");
            }
        }
    }

    private final String eventName;
    private final String correlationId;
    private final String status;
    private final String lastError;

    public SagaProgress(Id id, String eventName, String correlationId, String status, String lastError) {
        super(id);
        if (eventName == null || eventName.isBlank() || eventName.length() > 100
                || correlationId == null || correlationId.isBlank() || correlationId.length() > 100
                || status == null || status.isBlank() || status.length() > 50) {
            throw new IllegalArgumentException("Invalid saga progress");
        }
        this.eventName = eventName;
        this.correlationId = correlationId;
        this.status = status;
        this.lastError = lastError;
    }

    public SagaProgress withStatus(String status, String error) {
        return new SagaProgress(getId(), eventName, correlationId, status,
                error == null ? null : error.substring(0, Math.min(error.length(), 1000)));
    }

    public boolean isCompleted() { return "completed".equals(status); }
    public String eventName() { return eventName; }
    public String correlationId() { return correlationId; }
    public String status() { return status; }
    public String lastError() { return lastError; }
}
