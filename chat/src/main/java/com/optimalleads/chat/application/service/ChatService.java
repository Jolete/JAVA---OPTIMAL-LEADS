package com.optimalleads.chat.application.service;

import com.optimalleads.core.application.Command;
import com.optimalleads.core.application.Query;
import com.optimalleads.core.application.RequestPipeline;
import com.optimalleads.core.application.UnitOfWork;
import com.optimalleads.core.messaging.EventEnvelope;
import com.optimalleads.core.messaging.Outbox;
import com.optimalleads.chat.domain.conversation.Conversation;
import com.optimalleads.chat.domain.conversation.ConversationId;
import com.optimalleads.core.application.port.AggregateRepository;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ChatService {
    public record Create(@NotBlank @Size(max = 100) String title, String correlationId)
            implements Command<Conversation> {
    }
    public record Append(@NotBlank String id, @NotBlank String message, String correlationId)
            implements Command<Conversation> {
    }
    public record Update(@NotBlank String id, @NotBlank String title, String summary, List<String> messages,
                         String correlationId) implements Command<Conversation> {
    }
    public record Delete(@NotBlank String id, String correlationId) implements Command<Void> {
    }
    public record Get(@NotBlank String id) implements Query<Conversation> {
    }
    public record ListConversations() implements Query<List<Conversation>> {
    }

    private final AggregateRepository<Conversation, ConversationId> conversations;
    private final Outbox outbox;
    private final UnitOfWork unitOfWork;
    private final RequestPipeline pipeline;

    public ChatService(AggregateRepository<Conversation, ConversationId> conversations, Outbox outbox, UnitOfWork unitOfWork,
                       RequestPipeline pipeline) {
        this.conversations = conversations;
        this.outbox = outbox;
        this.unitOfWork = unitOfWork;
        this.pipeline = pipeline;
    }

    public Conversation create(Create command) {
        return pipeline.execute(command, () -> unitOfWork.execute(() -> {
            Conversation conversation = conversations.save(Conversation.create(command.title()));
            String id = conversation.getId().toString();
            outbox.add(EventEnvelope.domain(id, "ConversationCreated", command.correlationId(),
                    Map.of("conversation_id", id, "title", conversation.getTitle())));
            return conversation;
        }));
    }

    public Conversation append(String id, String message, String correlationId) {
        Append command = new Append(id, message, correlationId);
        return pipeline.execute(command, () -> {
            if (message.trim().length() > 500) {
                throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "Invalid message");
            }
            return unitOfWork.execute(() -> {
                Conversation conversation = requireConversation(id);
                conversation.append(message);
                conversation = conversations.save(conversation);
                String aggregateId = conversation.getId().toString();
                outbox.add(EventEnvelope.domain(aggregateId, "ConversationMessageAppended", correlationId,
                        Map.of("conversation_id", aggregateId, "message", message.trim())));
                return conversation;
            });
        });
    }

    public Conversation update(String id, String title, String summary, List<String> messages, String correlationId) {
        Update command = new Update(id, title, summary, messages, correlationId);
        return pipeline.execute(command, () -> {
            if (title.trim().length() > 100) {
                throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "Invalid title");
            }
            if (summary != null && summary.length() > 500) {
                throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "Invalid summary");
            }
            if (messages != null && messages.stream()
                    .anyMatch(message -> message == null || message.isBlank() || message.trim().length() > 500)) {
                throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "Invalid message");
            }
            return unitOfWork.execute(() -> {
                Conversation conversation = requireConversation(id);
                conversation.update(title, summary, messages == null ? null : messages.stream().map(String::trim).toList());
                conversation = conversations.save(conversation);
                Map<String, Object> payload = new LinkedHashMap<>();
                String aggregateId = conversation.getId().toString();
                payload.put("conversation_id", aggregateId);
                payload.put("title", conversation.getTitle());
                payload.put("summary", conversation.getSummary());
                payload.put("messages", conversation.getMessages());
                outbox.add(EventEnvelope.domain(aggregateId, "ConversationUpdated", correlationId, payload));
                return conversation;
            });
        });
    }

    public Conversation get(String id) {
        Get query = new Get(id);
        return pipeline.execute(query, () -> requireConversation(id));
    }

    private Conversation requireConversation(String id) {
        return ConversationId.tryParse(id).flatMap(conversations::findById)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Conversation not found"));
    }

    public List<Conversation> list() {
        return pipeline.execute(new ListConversations(), conversations::findAll);
    }

    public void delete(String id, String correlationId) {
        Delete command = new Delete(id, correlationId);
        pipeline.execute(command, () -> unitOfWork.execute(() -> {
            Conversation conversation = requireConversation(id);
            conversations.delete(conversation);
            String aggregateId = conversation.getId().toString();
            outbox.add(EventEnvelope.domain(aggregateId, "ConversationDeleted", correlationId,
                    Map.of("conversation_id", aggregateId)));
            return null;
        }));
    }
}
