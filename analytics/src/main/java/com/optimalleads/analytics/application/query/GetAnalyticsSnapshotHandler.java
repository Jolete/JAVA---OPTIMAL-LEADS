package com.optimalleads.analytics.application.query;

import an.awesome.pipelinr.Command;
import com.optimalleads.analytics.domain.AnalyticsConversation;
import com.optimalleads.analytics.domain.AnalyticsLead;
import com.optimalleads.core.application.AppError;
import com.optimalleads.core.application.port.AggregateRepository;
import io.vavr.control.Either;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class GetAnalyticsSnapshotHandler
        implements Command.Handler<GetAnalyticsSnapshotQuery, Either<List<AppError>, AnalyticsSnapshot>> {
    private final AggregateRepository<AnalyticsConversation, AnalyticsConversation.Id> conversations;
    private final AggregateRepository<AnalyticsLead, AnalyticsLead.Id> leads;

    public GetAnalyticsSnapshotHandler(
            AggregateRepository<AnalyticsConversation, AnalyticsConversation.Id> conversations,
            AggregateRepository<AnalyticsLead, AnalyticsLead.Id> leads) {
        this.conversations = conversations;
        this.leads = leads;
    }

    @Override
    public Either<List<AppError>, AnalyticsSnapshot> handle(GetAnalyticsSnapshotQuery query) {
        Map<String, AnalyticsSnapshot.Conversation> chats = new LinkedHashMap<>();
        conversations.findAll().forEach(row -> chats.put(row.getId().value(),
                new AnalyticsSnapshot.Conversation(row.getId().value(), row.title(), row.messageCount())));
        Map<String, AnalyticsSnapshot.Lead> leadRows = new LinkedHashMap<>();
        leads.findAll().forEach(row -> leadRows.put(row.getId().value(),
                new AnalyticsSnapshot.Lead(row.getId().value(), row.name(), row.stage())));
        return Either.right(new AnalyticsSnapshot("optimalleads", chats, leadRows));
    }
}
