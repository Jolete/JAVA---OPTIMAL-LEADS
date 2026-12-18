package com.optimalleads.chat.domain.conversation;

import com.optimalleads.chat.domain.conversation.valueobject.ConversationId;
import com.optimalleads.chat.domain.conversation.event.ConversationCreated;
import com.optimalleads.chat.domain.conversation.event.ConversationDeleted;
import com.optimalleads.chat.domain.conversation.event.ConversationMessageAppended;
import com.optimalleads.chat.domain.conversation.event.ConversationUpdated;
import com.optimalleads.core.domain.AggregateRoot;
import java.util.ArrayList;
import java.util.List;

public class Conversation extends AggregateRoot<ConversationId> {
    public static final int TITLE_MAX_LENGTH = 100;
    public static final int SUMMARY_MAX_LENGTH = 500;
    public static final int MESSAGE_MAX_LENGTH = 500;

    private String title;
    private String summary;
    private final List<String> messages;

    private Conversation(String title) {
        this(ConversationId.newId(), requireTitle(title), null, List.of());
        raiseDomainEvent(new ConversationCreated(getId(), this.title));
    }

    public static Conversation create(String title) {
        return new Conversation(title);
    }

    private Conversation(ConversationId id, String title, String summary, List<String> messages) {
        super(id);
        this.title = title;
        this.summary = summary;
        this.messages = new ArrayList<>(messages);
    }

    public static Conversation restore(ConversationId id, String title, String summary, List<String> messages) {
        return new Conversation(id, title, summary, messages);
    }

    public String getTitle() {
        return title;
    }

    public String getSummary() {
        return summary;
    }

    public List<String> getMessages() {
        return List.copyOf(messages);
    }

    public void append(String message) {
        String validatedMessage = requireMessage(message);
        messages.add(validatedMessage);
        raiseDomainEvent(new ConversationMessageAppended(getId(), validatedMessage));
    }

    public void update(String title, String summary, List<String> messages) {
        String validatedTitle = requireTitle(title);
        if (summary != null && summary.isBlank()) {
            throw new IllegalArgumentException(ConversationErrors.SUMMARY_BLANK);
        }
        if (summary != null && summary.length() > SUMMARY_MAX_LENGTH) {
            throw new IllegalArgumentException(ConversationErrors.SUMMARY_TOO_LONG);
        }
        List<String> validatedMessages = messages == null ? null : messages.stream()
                .map(Conversation::requireMessage).toList();
        this.title = validatedTitle;
        this.summary = summary;
        if (messages != null) {
            this.messages.clear();
            this.messages.addAll(validatedMessages);
        }
        raiseDomainEvent(new ConversationUpdated(getId(), this.title, this.summary, this.messages));
    }

    public void delete() {
        raiseDomainEvent(new ConversationDeleted(getId()));
    }

    private static String requireTitle(String title) {
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException(ConversationErrors.TITLE_REQUIRED);
        }
        if (title.length() > TITLE_MAX_LENGTH) {
            throw new IllegalArgumentException(ConversationErrors.TITLE_TOO_LONG);
        }
        return title;
    }

    private static String requireMessage(String message) {
        if (message == null || message.isBlank()) {
            throw new IllegalArgumentException(ConversationErrors.MESSAGE_REQUIRED);
        }
        if (message.length() > MESSAGE_MAX_LENGTH) {
            throw new IllegalArgumentException(ConversationErrors.MESSAGE_TOO_LONG);
        }
        return message;
    }
}
