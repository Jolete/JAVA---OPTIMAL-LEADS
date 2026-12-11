package com.optimalleads.analytics.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "processed_events")
public class ProcessedEvent {
    @Id @Column(length = 36)
    private String id;
    protected ProcessedEvent() {}
    public ProcessedEvent(String id) { this.id = id; }
    public String getId() { return id; }
}
