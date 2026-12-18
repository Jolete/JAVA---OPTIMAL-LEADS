package com.optimalleads.chat.application.command.conversation;

import an.awesome.pipelinr.Command;
import com.optimalleads.chat.application.event.ConversationEvents;
import com.optimalleads.chat.application.service.ConversationFinder;
import com.optimalleads.chat.domain.conversation.Conversation;
import com.optimalleads.chat.domain.conversation.valueobject.ConversationId;
import com.optimalleads.core.application.port.UnitOfWork;
import com.optimalleads.core.application.AppError;
import com.optimalleads.core.application.port.AggregateRepository;
import java.util.List;
import io.vavr.control.Either;
import org.springframework.stereotype.Component;

@Component
public class UpdateConversationHandler
        implements Command.Handler<UpdateConversationCommand, Either<List<AppError>, Conversation>> {
    private final AggregateRepository<Conversation, ConversationId> conversations;
    private final ConversationFinder finder;
    private final ConversationEvents events;
    private final UnitOfWork unitOfWork;

    public UpdateConversationHandler(AggregateRepository<Conversation, ConversationId> conversations,
                                     ConversationFinder finder, ConversationEvents events, UnitOfWork unitOfWork) {
        this.conversations = conversations;
        this.finder = finder;
        this.events = events;
        this.unitOfWork = unitOfWork;
    }

    @Override
    public Either<List<AppError>, Conversation> handle(UpdateConversationCommand command) {
        return unitOfWork.executeResult(() -> finder.find(command.conversationId()).map(found -> {
            found.update(command.title(), command.summary(), command.messages());
            Conversation saved = conversations.save(found);
            events.publish(found, command.correlationId());
            return saved;
        }));
    }
}
