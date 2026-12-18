package com.optimalleads.saga.application.command;

import com.optimalleads.core.application.ResultCommand;
import com.optimalleads.core.messaging.EventEnvelope;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;

public record HandleSagaEventCommand(@NotNull @Valid EventEnvelope event) implements ResultCommand<Void> {
    @AssertTrue(message = "correlation ID is required")
    public boolean isCorrelationIdPresent() {
        return event == null || (event.correlationId() != null && !event.correlationId().isBlank());
    }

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
