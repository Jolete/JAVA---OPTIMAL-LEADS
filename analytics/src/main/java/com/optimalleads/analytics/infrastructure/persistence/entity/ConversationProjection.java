package com.optimalleads.analytics.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "conversation_projection")
public class ConversationProjection {
    @Id @Column(length = 36)
    private String id;
    @Column(nullable = false, length = 255)
    private String title;
    private int messageCount;
    @Version
    private long version;

    protected ConversationProjection() {}
    public ConversationProjection(String id, String title) { this.id = id; this.title = title; }
    public void setTitle(String title) { this.title = title; }
    public void setMessageCount(int messageCount) { this.messageCount = messageCount; }
    public String getId() { return id; }
    public String getTitle() { return title; }
    public int getMessageCount() { return messageCount; }
}
