package com.optimalleads.chat.application.query.conversation;

import com.optimalleads.chat.domain.conversation.Conversation;
import com.optimalleads.core.application.ResultQuery;
import com.optimalleads.core.application.query.PageResult;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record PageConversationsQuery(
        @Min(0) int page,
        @Min(1) @Max(100) int size,
        @NotBlank @Pattern(regexp = "id|title") String sort,
        @NotBlank @Pattern(regexp = "(?i)asc|desc") String direction)
        implements ResultQuery<PageResult<Conversation>> {
}
