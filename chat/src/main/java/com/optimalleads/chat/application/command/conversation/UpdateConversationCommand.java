package com.optimalleads.chat.application.command.conversation;

import com.optimalleads.chat.domain.conversation.Conversation;
import com.optimalleads.chat.domain.conversation.ConversationErrors;
import com.optimalleads.core.application.ResultCommand;
import com.optimalleads.core.application.validation.OptionalNotBlank;
import com.optimalleads.core.application.validation.RequiredText;
import com.optimalleads.core.application.validation.RequiredUuid;
import jakarta.validation.constraints.Size;
import java.util.List;

public record UpdateConversationCommand(
        @RequiredUuid String conversationId,
        @RequiredText(max = Conversation.TITLE_MAX_LENGTH, requiredMessage = ConversationErrors.TITLE_REQUIRED,
                lengthMessage = ConversationErrors.TITLE_TOO_LONG) String title,
        @OptionalNotBlank(message = ConversationErrors.SUMMARY_BLANK)
        @Size(max = Conversation.SUMMARY_MAX_LENGTH, message = ConversationErrors.SUMMARY_TOO_LONG)
        String summary,
        List<@RequiredText(max = Conversation.MESSAGE_MAX_LENGTH,
                requiredMessage = ConversationErrors.MESSAGE_REQUIRED,
                lengthMessage = ConversationErrors.MESSAGE_TOO_LONG) String> messages,
        @OptionalNotBlank @Size(max = 100) String correlationId) implements ResultCommand<Conversation> {
}
