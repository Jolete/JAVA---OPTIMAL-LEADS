package com.optimalleads.core.messaging;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

public record EventEnvelope(
        @JsonProperty("event_id") String eventId,
        @JsonProperty("aggregate_id") String aggregateId,
        @JsonProperty("event_name") String eventName,
        @JsonProperty("event_kind") String eventKind,
        @JsonProperty("correlation_id") String correlationId,
        @JsonProperty("causation_id") String causationId,
        @JsonProperty("occurred_at") String occurredAt,
        Map<String, Object> payload) {

    public static EventEnvelope domain(String aggregateId, String name, String correlationId,
                                       Map<String, Object> payload) {
        return new EventEnvelope(UUID.randomUUID().toString(), aggregateId, name, "domain",
                correlationId == null || correlationId.isBlank() ? aggregateId : correlationId,
                null, Instant.now().toString(), Collections.unmodifiableMap(new LinkedHashMap<>(payload)));
    }
}
