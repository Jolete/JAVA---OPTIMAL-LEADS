package com.optimalleads.leads.presentation.http.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;

public record StageRequest(String stage, @JsonProperty("correlation_id") String correlationId) {
}
