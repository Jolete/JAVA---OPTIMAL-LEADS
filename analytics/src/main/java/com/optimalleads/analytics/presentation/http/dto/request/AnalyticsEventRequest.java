package com.optimalleads.analytics.presentation.http.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.Map;

public record AnalyticsEventRequest(
        @JsonProperty("event_id") String eventId,
        @JsonProperty("aggregate_id") String aggregateId,
        @JsonProperty("event_name") String eventName,
        @JsonProperty("event_kind") String eventKind,
        @JsonProperty("correlation_id") String correlationId,
        @JsonProperty("causation_id") String causationId,
        @JsonProperty("occurred_at") String occurredAt,
        Map<String, Object> payload) {
}
