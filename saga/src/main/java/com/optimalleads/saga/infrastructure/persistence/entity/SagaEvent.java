package com.optimalleads.saga.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "saga_events")
public class SagaEvent {
    @Id @Column(length = 36)
    private String id;
    @Column(nullable = false, length = 100)
    private String eventName;
    @Column(nullable = false, length = 100)
    private String correlationId;
    @Column(nullable = false, length = 50)
    private String status;
    @Column(length = 1000)
    private String lastError;
    @Version
    private long version;

    protected SagaEvent() {}
    public SagaEvent(String id, String eventName, String correlationId) {
        this.id = id;
        this.eventName = eventName;
        this.correlationId = correlationId;
    }
    public void setStatus(String status, String error) {
        this.status = status;
        this.lastError = error == null ? null : error.substring(0, Math.min(error.length(), 1000));
    }
    public String getId() { return id; }
    public String getEventName() { return eventName; }
    public String getCorrelationId() { return correlationId; }
    public String getStatus() { return status; }
    public String getLastError() { return lastError; }
}
