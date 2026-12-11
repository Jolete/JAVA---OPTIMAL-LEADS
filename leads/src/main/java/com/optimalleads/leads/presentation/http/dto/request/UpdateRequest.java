package com.optimalleads.leads.presentation.http.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

public record UpdateRequest(String name, String stage, List<String> notes,
                            @JsonProperty("correlation_id") String correlationId) {
}
