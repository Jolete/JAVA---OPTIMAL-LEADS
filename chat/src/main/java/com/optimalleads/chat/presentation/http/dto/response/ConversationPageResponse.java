package com.optimalleads.chat.presentation.http.dto.response;

import java.util.List;

public record ConversationPageResponse(List<ConversationResponse> items, long total, int page, int size) {
    public ConversationPageResponse {
        items = List.copyOf(items);
    }
}
