package com.optimalleads.analytics.presentation.http.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.Map;

public record AnalyticsSnapshotResponse(String id, Map<String, ConversationSummary> conversations,
                                        Map<String, LeadSummary> leads) {
    public record ConversationSummary(String id, String title,
                                      @JsonProperty("message_count") int messageCount) {
    }

    public record LeadSummary(String id, String name, String stage) {
    }
}
