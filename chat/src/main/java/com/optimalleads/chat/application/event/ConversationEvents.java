package com.optimalleads.chat.application.event;

import an.awesome.pipelinr.Pipeline;
import com.optimalleads.chat.domain.conversation.Conversation;
import com.optimalleads.chat.domain.conversation.event.ConversationEvent;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Component
public class ConversationEvents {
    private final Pipeline pipeline;

    public ConversationEvents(Pipeline pipeline) {
        this.pipeline = pipeline;
    }

    public void publish(Conversation conversation, String correlationId) {
        if (!TransactionSynchronizationManager.isActualTransactionActive()
                || !TransactionSynchronizationManager.isSynchronizationActive()) {
            throw new IllegalStateException("Conversation events require an active transaction");
        }
        var pending = conversation.getDomainEvents();
        for (var event : pending) {
            if (!(event instanceof ConversationEvent conversationEvent)) {
                throw new IllegalStateException("Unsupported conversation domain event: " + event.getClass().getName());
            }
            pipeline.send(new ConversationEventNotification(conversationEvent, correlationId));
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                pending.forEach(conversation::removeDomainEvent);
            }
        });
    }
}
