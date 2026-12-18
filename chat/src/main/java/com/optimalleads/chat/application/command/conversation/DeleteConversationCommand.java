package com.optimalleads.chat.application.command.conversation;

import com.optimalleads.core.application.ResultCommand;
import com.optimalleads.core.application.validation.OptionalNotBlank;
import com.optimalleads.core.application.validation.RequiredUuid;
import jakarta.validation.constraints.Size;

public record DeleteConversationCommand(
        @RequiredUuid String conversationId,
        @OptionalNotBlank @Size(max = 100) String correlationId) implements ResultCommand<Void> {
}
