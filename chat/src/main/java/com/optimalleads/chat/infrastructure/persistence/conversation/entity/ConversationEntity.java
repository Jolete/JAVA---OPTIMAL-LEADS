package com.optimalleads.chat.infrastructure.persistence.conversation.entity;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "conversations")
public class ConversationEntity {
    @Id
    @Column(length = 36)
    private String id;

    @Column(nullable = false, length = 255)
    private String title;

    @Column(length = 500)
    private String summary;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "conversation_messages", joinColumns = @JoinColumn(name = "conversation_id"))
    @OrderColumn(name = "message_order")
    @Column(name = "message", nullable = false, length = 4000)
    private List<String> messages = new ArrayList<>();

    @Version
    private long version;

    protected ConversationEntity() {
    }

    public ConversationEntity(String id, String title, String summary, List<String> messages) {
        this.id = id;
        this.title = title;
        this.summary = summary;
        this.messages = new ArrayList<>(messages);
    }

    public void update(String title, String summary, List<String> messages) {
        this.title = title;
        this.summary = summary;
        this.messages.clear();
        this.messages.addAll(messages);
    }

    public String getId() {
        return id;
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
}
