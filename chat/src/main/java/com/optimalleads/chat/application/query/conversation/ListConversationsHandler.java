package com.optimalleads.chat.application.query.conversation;

import an.awesome.pipelinr.Command;
import com.optimalleads.chat.domain.conversation.Conversation;
import com.optimalleads.chat.domain.conversation.valueobject.ConversationId;
import com.optimalleads.core.application.port.AggregateRepository;
import com.optimalleads.core.application.AppError;
import io.vavr.control.Either;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class ListConversationsHandler
        implements Command.Handler<ListConversationsQuery, Either<List<AppError>, List<Conversation>>> {
    private final AggregateRepository<Conversation, ConversationId> conversations;

    public ListConversationsHandler(AggregateRepository<Conversation, ConversationId> conversations) {
        this.conversations = conversations;
    }

    @Override
    public Either<List<AppError>, List<Conversation>> handle(ListConversationsQuery query) {
        return Either.right(conversations.findAll());
    }
}
