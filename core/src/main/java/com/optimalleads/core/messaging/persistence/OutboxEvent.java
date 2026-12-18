package com.optimalleads.core.messaging.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Persisted outbox entry containing the serialized message and publication state.
 * A null publication timestamp identifies an event pending delivery.
 */
@Entity
@Table(name = "outbox_events")
public class OutboxEvent {
    @Id
    @Column(length = 36)
    private String id;

    @Column(nullable = false, length = 64)
    private String aggregateId;

    @Column(nullable = false, columnDefinition = "varchar(max)")
    private String body;

    @Column(nullable = false)
    @JdbcTypeCode(SqlTypes.TIMESTAMP)
    private Instant createdAt;

    @JdbcTypeCode(SqlTypes.TIMESTAMP)
    private Instant publishedAt;

    protected OutboxEvent() {
    }

    public OutboxEvent(String id, String aggregateId, String body) {
        this.id = id;
        this.aggregateId = aggregateId;
        this.body = body;
        this.createdAt = Instant.now();
    }

    public String getId() {
        return id;
    }

    public String getBody() {
        return body;
    }

    public String getAggregateId() {
        return aggregateId;
    }

    public void markPublished() {
        this.publishedAt = Instant.now();
    }
}
