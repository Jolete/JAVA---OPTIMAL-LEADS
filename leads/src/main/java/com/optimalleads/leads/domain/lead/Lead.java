package com.optimalleads.leads.domain.lead;

import com.optimalleads.core.domain.AggregateRoot;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class Lead extends AggregateRoot<LeadId> {
    private static final Set<String> STAGES = Set.of("new", "contacted", "qualified", "closed_won", "closed_lost");
    private static final int MAX_NAME_LENGTH = 100;
    private static final int MAX_GENERATED_NAME_LENGTH = 124;

    private String name;
    private String stage;
    private String conversationId;
    private final List<String> notes;

    public Lead(String name, String conversationId) {
        this(conversationId == null ? LeadId.newId() : LeadId.fromConversation(conversationId),
                name, "new", conversationId, List.of());
    }

    private Lead(LeadId id, String name, String stage, String conversationId, List<String> notes) {
        super(id);
        this.name = requireName(name, conversationId == null ? MAX_NAME_LENGTH : MAX_GENERATED_NAME_LENGTH);
        this.stage = requireStage(stage);
        this.conversationId = conversationId;
        this.notes = requireNotes(notes);
    }

    public static Lead restore(LeadId id, String name, String stage, String conversationId, List<String> notes) {
        return new Lead(id, name, stage, conversationId, notes);
    }

    private static String requireName(String value, int maxLength) {
        if (value == null || value.isBlank() || value.trim().length() > maxLength) {
            throw new IllegalArgumentException("Invalid lead name");
        }
        return value.trim();
    }

    public void changeStage(String value) {
        stage = requireStage(value);
    }

    public void update(String name, String stage, List<String> notes) {
        int maxLength = conversationId != null && this.name.equals(name)
                ? MAX_GENERATED_NAME_LENGTH : MAX_NAME_LENGTH;
        String validatedName = requireName(name, maxLength);
        String validatedStage = stage == null ? this.stage : requireStage(stage);
        List<String> validatedNotes = notes == null ? null : requireNotes(notes);
        this.name = validatedName;
        this.stage = validatedStage;
        if (validatedNotes != null) {
            this.notes.clear();
            this.notes.addAll(validatedNotes);
        }
    }

    private static String requireStage(String value) {
        if (value == null || !STAGES.contains(value.trim().toLowerCase(Locale.ROOT))) {
            throw new IllegalArgumentException("Invalid lead stage");
        }
        return value.trim().toLowerCase(Locale.ROOT);
    }

    private static List<String> requireNotes(List<String> values) {
        if (values.stream().anyMatch(note -> note == null || note.length() > 4000)) {
            throw new IllegalArgumentException("Invalid lead notes");
        }
        return new ArrayList<>(values);
    }

    public String getName() { return name; }
    public String getStage() { return stage; }
    public String getConversationId() { return conversationId; }
    public List<String> getNotes() { return List.copyOf(notes); }
}
