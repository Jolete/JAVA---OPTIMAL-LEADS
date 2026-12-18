package com.optimalleads.chat.application.service;

import com.optimalleads.chat.domain.conversation.Conversation;
import com.optimalleads.chat.domain.conversation.ConversationErrors;
import com.optimalleads.chat.domain.conversation.valueobject.ConversationId;
import com.optimalleads.core.application.AppError;
import com.optimalleads.core.application.port.AggregateRepository;
import io.vavr.control.Either;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class ConversationFinder {
    private final AggregateRepository<Conversation, ConversationId> conversations;

    public ConversationFinder(AggregateRepository<Conversation, ConversationId> conversations) {
        this.conversations = conversations;
    }

    public Either<List<AppError>, Conversation> find(String id) {
        return conversations.findById(ConversationId.parse(id))
                .<Either<List<AppError>, Conversation>>map(Either::right)
                .orElseGet(() -> Either.left(List.of(AppError.notFound(ConversationErrors.NOT_FOUND_CODE,
                        ConversationErrors.NOT_FOUND))));
    }
}
