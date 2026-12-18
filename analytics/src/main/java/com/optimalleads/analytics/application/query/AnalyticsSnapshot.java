package com.optimalleads.analytics.application.query;

import java.util.Map;

public record AnalyticsSnapshot(String id, Map<String, Conversation> conversations, Map<String, Lead> leads) {
    public record Conversation(String id, String title, int messageCount) {}
    public record Lead(String id, String name, String stage) {}
}
