package com.optimalleads.analytics.application.command;

import com.optimalleads.core.application.ResultCommand;
import com.optimalleads.core.messaging.EventEnvelope;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;

public record IngestAnalyticsEventCommand(@NotNull @Valid EventEnvelope event) implements ResultCommand<Void> {
    @AssertTrue(message = "Event payload is missing required fields")
    public boolean isPayloadValid() {
        if (event == null || event.payload() == null) {
            return true;
        }
        return switch (event.eventName() == null ? "" : event.eventName()) {
            case "ConversationCreated" -> hasText("conversation_id") && hasText("title");
            case "ConversationMessageAppended" -> hasText("conversation_id");
            case "LeadCreated" -> hasText("lead_id") && hasText("name");
            case "LeadStageChanged" -> hasText("lead_id") && hasText("stage");
            default -> true;
        };
    }

    private boolean hasText(String key) {
        Object value = event.payload().get(key);
        return value instanceof String text && !text.isBlank();
    }
}
