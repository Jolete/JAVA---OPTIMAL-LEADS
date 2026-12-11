package com.optimalleads.chat.domain.conversation;

import com.optimalleads.core.domain.AggregateRoot;
import java.util.ArrayList;
import java.util.List;

public class Conversation extends AggregateRoot<ConversationId> {
    private String title;
    private String summary;
    private final List<String> messages;

    private Conversation(String title) {
        this(ConversationId.newId(), title.trim(), null, List.of());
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
        messages.add(message);
    }

    public void update(String title, String summary, List<String> messages) {
        this.title = title.trim();
        this.summary = summary == null ? null : summary.trim();
        if (messages != null) {
            this.messages.clear();
            this.messages.addAll(messages);
        }
    }
}
