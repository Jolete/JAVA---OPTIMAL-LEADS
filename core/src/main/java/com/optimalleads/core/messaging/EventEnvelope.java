package com.optimalleads.core.messaging;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Message describing an event and the context needed to process and trace it.
 *
 * @param eventId identifier used to recognize the same event on redelivery
 * @param aggregateId identifier of the aggregate associated with the event
 * @param eventName name describing what happened
 * @param eventKind category of the event, such as {@code domain}
 * @param correlationId identifier linking events in the same workflow
 * @param causationId identifier of the event or action that caused this event
 * @param occurredAt timestamp describing when the event occurred
 * @param payload event-specific data
 */
public record EventEnvelope(
        @JsonProperty("event_id") @NotBlank @Size(max = 36) String eventId,
        @JsonProperty("aggregate_id") String aggregateId,
        @JsonProperty("event_name") @NotBlank @Size(max = 100) String eventName,
        @JsonProperty("event_kind") String eventKind,
        @JsonProperty("correlation_id") @Size(max = 100) String correlationId,
        @JsonProperty("causation_id") String causationId,
        @JsonProperty("occurred_at") String occurredAt,
        @NotNull Map<String, Object> payload) {

    public static EventEnvelope domain(String aggregateId, String name, String correlationId,
                                       Map<String, Object> payload) {
        return new EventEnvelope(UUID.randomUUID().toString(), aggregateId, name, "domain",
                correlationId == null || correlationId.isBlank() ? aggregateId : correlationId,
                null, Instant.now().toString(), Collections.unmodifiableMap(new LinkedHashMap<>(payload)));
    }
}
