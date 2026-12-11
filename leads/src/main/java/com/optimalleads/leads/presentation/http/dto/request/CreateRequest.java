package com.optimalleads.leads.presentation.http.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;

public record CreateRequest(String name, @JsonProperty("correlation_id") String correlationId) {
}
