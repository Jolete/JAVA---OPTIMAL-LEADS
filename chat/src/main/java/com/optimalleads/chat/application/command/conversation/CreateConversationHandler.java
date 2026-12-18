package com.optimalleads.chat.application.command.conversation;

import an.awesome.pipelinr.Command;
import com.optimalleads.chat.application.event.ConversationEvents;
import com.optimalleads.chat.domain.conversation.Conversation;
import com.optimalleads.chat.domain.conversation.valueobject.ConversationId;
import com.optimalleads.core.application.port.UnitOfWork;
import com.optimalleads.core.application.AppError;
import com.optimalleads.core.application.port.AggregateRepository;
import java.util.List;
import io.vavr.control.Either;
import org.springframework.stereotype.Component;

@Component
public class CreateConversationHandler
        implements Command.Handler<CreateConversationCommand, Either<List<AppError>, Conversation>> {
    private final AggregateRepository<Conversation, ConversationId> conversations;
    private final ConversationEvents events;
    private final UnitOfWork unitOfWork;

    public CreateConversationHandler(AggregateRepository<Conversation, ConversationId> conversations,
                                    ConversationEvents events, UnitOfWork unitOfWork) {
        this.conversations = conversations;
        this.events = events;
        this.unitOfWork = unitOfWork;
    }

    @Override
    public Either<List<AppError>, Conversation> handle(CreateConversationCommand command) {
        return unitOfWork.executeResult(() -> {
            Conversation conversation = Conversation.create(command.title());
            Conversation saved = conversations.save(conversation);
            events.publish(conversation, command.correlationId());
            return Either.right(saved);
        });
    }
}
