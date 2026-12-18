package com.optimalleads.chat.application.command.conversation;

import com.optimalleads.chat.domain.conversation.Conversation;
import com.optimalleads.chat.domain.conversation.ConversationErrors;
import com.optimalleads.core.application.ResultCommand;
import com.optimalleads.core.application.validation.OptionalNotBlank;
import com.optimalleads.core.application.validation.RequiredText;
import com.optimalleads.core.application.validation.RequiredUuid;
import jakarta.validation.constraints.Size;

public record AppendConversationMessageCommand(
        @RequiredUuid String conversationId,
        @RequiredText(max = Conversation.MESSAGE_MAX_LENGTH,
                requiredMessage = ConversationErrors.MESSAGE_REQUIRED,
                lengthMessage = ConversationErrors.MESSAGE_TOO_LONG) String message,
        @OptionalNotBlank @Size(max = 100) String correlationId) implements ResultCommand<Conversation> {
}
