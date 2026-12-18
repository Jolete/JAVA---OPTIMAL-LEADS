package com.optimalleads.chat.application.event;

import an.awesome.pipelinr.Notification;
import com.optimalleads.chat.domain.conversation.event.ConversationEvent;
import com.optimalleads.chat.domain.conversation.event.ConversationCreated;
import com.optimalleads.chat.domain.conversation.event.ConversationDeleted;
import com.optimalleads.chat.domain.conversation.event.ConversationMessageAppended;
import com.optimalleads.chat.domain.conversation.event.ConversationUpdated;
import com.optimalleads.core.application.port.EventOutbox;
import com.optimalleads.core.messaging.EventEnvelope;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class ConversationEventHandler implements Notification.Handler<ConversationEventNotification> {
    private final EventOutbox outbox;

    public ConversationEventHandler(EventOutbox outbox) {
        this.outbox = outbox;
    }

    @Override
    public void handle(ConversationEventNotification notification) {
        ConversationEvent event = notification.event();
        String id = event.conversationId().toString();
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("conversation_id", id);
        String name = switch (event) {
            case ConversationCreated created -> {
                payload.put("title", created.title());
                yield "ConversationCreated";
            }
            case ConversationMessageAppended appended -> {
                payload.put("message", appended.message());
                yield "ConversationMessageAppended";
            }
            case ConversationUpdated updated -> {
                payload.put("title", updated.title());
                payload.put("summary", updated.summary());
                payload.put("messages", updated.messages());
                yield "ConversationUpdated";
            }
            case ConversationDeleted ignored -> "ConversationDeleted";
        };
        String correlationId = notification.correlationId();
        outbox.add(new EventEnvelope(event.eventId().toString(), id, name, "domain",
                correlationId == null || correlationId.isBlank() ? id : correlationId,
                null, event.occurredAt().toString(), payload));
    }
}
