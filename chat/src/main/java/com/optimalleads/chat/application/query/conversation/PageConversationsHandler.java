package com.optimalleads.chat.application.query.conversation;

import an.awesome.pipelinr.Command;
import com.optimalleads.chat.domain.conversation.Conversation;
import com.optimalleads.chat.domain.conversation.valueobject.ConversationId;
import com.optimalleads.core.application.port.AggregateRepository;
import com.optimalleads.core.application.AppError;
import com.optimalleads.core.application.query.PageRequest;
import com.optimalleads.core.application.query.PageResult;
import com.optimalleads.core.application.query.QuerySpecification;
import java.util.Locale;
import java.util.List;
import io.vavr.control.Either;
import org.springframework.stereotype.Component;

@Component
public class PageConversationsHandler
        implements Command.Handler<PageConversationsQuery, Either<List<AppError>, PageResult<Conversation>>> {
    private final AggregateRepository<Conversation, ConversationId> conversations;

    public PageConversationsHandler(AggregateRepository<Conversation, ConversationId> conversations) {
        this.conversations = conversations;
    }

    @Override
    public Either<List<AppError>, PageResult<Conversation>> handle(PageConversationsQuery query) {
        var page = new PageRequest(query.page(), query.size(), query.sort(),
                PageRequest.Direction.valueOf(query.direction().toUpperCase(Locale.ROOT)));
        return Either.right(conversations.findPage(QuerySpecification.all(), page));
    }
}
