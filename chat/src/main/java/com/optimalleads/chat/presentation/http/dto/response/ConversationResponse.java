package com.optimalleads.chat.presentation.http.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

public record ConversationResponse(@JsonProperty("conversation_id") String conversationId,
                                   String title, List<String> messages) {
}
