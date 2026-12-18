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
public class DeleteConversationHandler
        implements Command.Handler<DeleteConversationCommand, Either<List<AppError>, Void>> {
    private final AggregateRepository<Conversation, ConversationId> conversations;
    private final ConversationFinder finder;
    private final ConversationEvents events;
    private final UnitOfWork unitOfWork;

    public DeleteConversationHandler(AggregateRepository<Conversation, ConversationId> conversations,
                                    ConversationFinder finder, ConversationEvents events, UnitOfWork unitOfWork) {
        this.conversations = conversations;
        this.finder = finder;
        this.events = events;
        this.unitOfWork = unitOfWork;
    }

    @Override
    public Either<List<AppError>, Void> handle(DeleteConversationCommand command) {
        return unitOfWork.executeResult(() -> finder.find(command.conversationId()).map(conversation -> {
            conversation.delete();
            conversations.delete(conversation);
            events.publish(conversation, command.correlationId());
            return (Void) null;
        }));
    }
}
