package com.optimalleads.chat.domain.conversation;

public final class ConversationErrors {
    public static final String TITLE_REQUIRED = "Conversation title cannot be empty";
    public static final String TITLE_TOO_LONG = "Conversation title cannot exceed "
            + Conversation.TITLE_MAX_LENGTH + " characters";
    public static final String MESSAGE_REQUIRED = "Conversation message cannot be empty";
    public static final String MESSAGE_TOO_LONG = "Conversation message cannot exceed "
            + Conversation.MESSAGE_MAX_LENGTH + " characters";
    public static final String SUMMARY_TOO_LONG = "Conversation summary cannot exceed "
            + Conversation.SUMMARY_MAX_LENGTH + " characters";
    public static final String SUMMARY_BLANK = "Conversation summary cannot be blank";
    public static final String NOT_FOUND_CODE = "conversation.not_found";
    public static final String NOT_FOUND = "Conversation not found";

    private ConversationErrors() {}
}
