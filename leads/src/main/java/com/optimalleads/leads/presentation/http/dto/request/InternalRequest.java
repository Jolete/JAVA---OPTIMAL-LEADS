package com.optimalleads.leads.presentation.http.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;

public record InternalRequest(@JsonProperty("conversation_id") String conversationId, String title,
                              @JsonProperty("correlation_id") String correlationId) {
}
