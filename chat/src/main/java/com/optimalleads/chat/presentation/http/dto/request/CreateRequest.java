package com.optimalleads.chat.presentation.http.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;

public record CreateRequest(String title, @JsonProperty("correlation_id") String correlationId) {
}
