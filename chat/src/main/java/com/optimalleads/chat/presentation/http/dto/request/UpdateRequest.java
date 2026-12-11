package com.optimalleads.chat.presentation.http.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

public record UpdateRequest(String title, String summary, List<String> messages,
                            @JsonProperty("correlation_id") String correlationId) {
}
