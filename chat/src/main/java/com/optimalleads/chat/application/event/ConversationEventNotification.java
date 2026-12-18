package com.optimalleads.chat.application.event;

import an.awesome.pipelinr.Notification;
import com.optimalleads.chat.domain.conversation.event.ConversationEvent;

public record ConversationEventNotification(ConversationEvent event, String correlationId) implements Notification {
}
