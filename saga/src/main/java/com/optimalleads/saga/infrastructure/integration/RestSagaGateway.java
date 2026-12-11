package com.optimalleads.saga.infrastructure.integration;

import com.optimalleads.saga.application.port.SagaGateway;
import com.optimalleads.core.messaging.EventEnvelope;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class RestSagaGateway implements SagaGateway {
    private final RestClient leads;
    private final RestClient analytics;

    public RestSagaGateway(@Value("${optimalleads.leads.url}") String leadsUrl,
                           @Value("${optimalleads.analytics.url}") String analyticsUrl) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(10000);
        this.leads = RestClient.builder().baseUrl(leadsUrl).requestFactory(factory).build();
        this.analytics = RestClient.builder().baseUrl(analyticsUrl).requestFactory(factory).build();
    }

    @Override
    public void ingest(EventEnvelope event) {
        analytics.post().uri("/internal/events").body(event).retrieve().toBodilessEntity();
    }

    @Override
    public void createLead(String conversationId, String title, String correlationId) {
        leads.post().uri("/internal/leads/from-conversation")
                .body(Map.of("conversation_id", conversationId, "title", title, "correlation_id", correlationId))
                .retrieve().toBodilessEntity();
    }
}
