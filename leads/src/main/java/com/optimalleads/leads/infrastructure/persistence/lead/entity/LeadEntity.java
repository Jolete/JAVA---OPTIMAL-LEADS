package com.optimalleads.leads.infrastructure.persistence.lead.entity;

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
@Table(name = "leads")
public class LeadEntity {
    @Id
    @Column(length = 36)
    private String id;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(nullable = false, length = 32)
    private String stage;

    @Column(length = 36)
    private String conversationId;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "lead_notes", joinColumns = @JoinColumn(name = "lead_id"))
    @OrderColumn(name = "note_order")
    @Column(name = "note", nullable = false, length = 4000)
    private List<String> notes = new ArrayList<>();

    @Version
    private long version;

    protected LeadEntity() {
    }

    public LeadEntity(String id, String name, String stage, String conversationId, List<String> notes) {
        this.id = id;
        this.name = name;
        this.stage = stage;
        this.conversationId = conversationId;
        this.notes = new ArrayList<>(notes);
    }

    public void update(String name, String stage, String conversationId, List<String> notes) {
        this.name = name;
        this.stage = stage;
        this.conversationId = conversationId;
        this.notes.clear();
        this.notes.addAll(notes);
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getStage() {
        return stage;
    }

    public String getConversationId() {
        return conversationId;
    }

    public List<String> getNotes() {
        return List.copyOf(notes);
    }
}
