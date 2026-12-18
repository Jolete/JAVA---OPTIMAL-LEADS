package com.optimalleads.analytics.presentation.http.mapper;

import com.optimalleads.analytics.application.command.IngestAnalyticsEventCommand;
import com.optimalleads.analytics.application.query.AnalyticsSnapshot;
import com.optimalleads.analytics.application.query.GetAnalyticsSnapshotQuery;
import com.optimalleads.analytics.presentation.http.dto.request.AnalyticsEventRequest;
import com.optimalleads.analytics.presentation.http.dto.response.AnalyticsSnapshotResponse;
import com.optimalleads.core.messaging.EventEnvelope;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
public class AnalyticsHttpMapper {
    public EventEnvelope toEventEnvelope(AnalyticsEventRequest request) {
        return new EventEnvelope(request.eventId(), request.aggregateId(), request.eventName(), request.eventKind(),
                request.correlationId(), request.causationId(), request.occurredAt(), request.payload());
    }

    public IngestAnalyticsEventCommand toCommand(AnalyticsEventRequest request) {
        return new IngestAnalyticsEventCommand(toEventEnvelope(request));
    }

    public GetAnalyticsSnapshotQuery toSnapshotQuery() {
        return new GetAnalyticsSnapshotQuery();
    }

    public AnalyticsSnapshotResponse toResponse(AnalyticsSnapshot snapshot) {
        Map<String, AnalyticsSnapshotResponse.ConversationSummary> conversations =
                mapValues(snapshot.conversations(), conversation ->
                        new AnalyticsSnapshotResponse.ConversationSummary(
                                conversation.id(), conversation.title(), conversation.messageCount()));
        Map<String, AnalyticsSnapshotResponse.LeadSummary> leads =
                mapValues(snapshot.leads(), lead ->
                        new AnalyticsSnapshotResponse.LeadSummary(lead.id(), lead.name(), lead.stage()));
        return new AnalyticsSnapshotResponse(snapshot.id(), conversations, leads);
    }

    private static <S, T> Map<String, T> mapValues(Map<String, S> values, Function<S, T> mapper) {
        return values.entrySet().stream().collect(Collectors.toMap(
                Map.Entry::getKey, entry -> mapper.apply(entry.getValue()), (first, ignored) -> first,
                LinkedHashMap::new));
    }
}
