package com.optimalleads.chat.application.command.conversation;

import com.optimalleads.chat.domain.conversation.Conversation;
import com.optimalleads.chat.domain.conversation.ConversationErrors;
import com.optimalleads.core.application.ResultCommand;
import com.optimalleads.core.application.validation.OptionalNotBlank;
import com.optimalleads.core.application.validation.RequiredText;
import jakarta.validation.constraints.Size;

public record CreateConversationCommand(
        @RequiredText(max = Conversation.TITLE_MAX_LENGTH, requiredMessage = ConversationErrors.TITLE_REQUIRED,
                lengthMessage = ConversationErrors.TITLE_TOO_LONG) String title,
        @OptionalNotBlank @Size(max = 100) String correlationId) implements ResultCommand<Conversation> {
}
