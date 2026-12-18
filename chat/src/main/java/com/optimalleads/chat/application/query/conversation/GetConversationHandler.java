package com.optimalleads.chat.application.query.conversation;

import an.awesome.pipelinr.Command;
import com.optimalleads.chat.application.service.ConversationFinder;
import com.optimalleads.chat.domain.conversation.Conversation;
import com.optimalleads.core.application.AppError;
import io.vavr.control.Either;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class GetConversationHandler
        implements Command.Handler<GetConversationQuery, Either<List<AppError>, Conversation>> {
    private final ConversationFinder finder;

    public GetConversationHandler(ConversationFinder finder) {
        this.finder = finder;
    }

    @Override
    public Either<List<AppError>, Conversation> handle(GetConversationQuery query) {
        return finder.find(query.conversationId());
    }
}
