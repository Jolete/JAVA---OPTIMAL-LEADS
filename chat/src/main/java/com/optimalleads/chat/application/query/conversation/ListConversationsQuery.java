package com.optimalleads.chat.application.query.conversation;

import com.optimalleads.chat.domain.conversation.Conversation;
import com.optimalleads.core.application.ResultQuery;
import java.util.List;

public record ListConversationsQuery() implements ResultQuery<List<Conversation>> {
}
