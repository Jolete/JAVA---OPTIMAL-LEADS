package com.optimalleads.chat.presentation.http.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;

public record MessageRequest(String message, @JsonProperty("correlation_id") String correlationId) {
}
