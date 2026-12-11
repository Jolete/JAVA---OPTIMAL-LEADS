package com.optimalleads.analytics.infrastructure.persistence.configuration;

import com.optimalleads.analytics.domain.AnalyticsConversation;
import com.optimalleads.analytics.domain.AnalyticsLead;
import com.optimalleads.analytics.domain.ProcessedAnalyticsEvent;
import com.optimalleads.analytics.infrastructure.persistence.entity.ConversationProjection;
import com.optimalleads.analytics.infrastructure.persistence.entity.LeadProjection;
import com.optimalleads.analytics.infrastructure.persistence.entity.ProcessedEvent;
import com.optimalleads.core.application.port.AggregateRepository;
import com.optimalleads.core.persistence.AggregatePersistenceMapper;
import com.optimalleads.core.persistence.JpaAggregateRepositoryAdapter;
import jakarta.persistence.EntityManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.support.SimpleJpaRepository;

@Configuration
public class AnalyticsPersistenceConfiguration {
    @Bean
    AggregateRepository<AnalyticsConversation, AnalyticsConversation.Id> analyticsConversations(EntityManager em) {
        var mapper = new AggregatePersistenceMapper<AnalyticsConversation, AnalyticsConversation.Id,
                ConversationProjection, String>() {
            public Class<AnalyticsConversation.Id> domainIdType() { return AnalyticsConversation.Id.class; }
            public String toPersistenceId(AnalyticsConversation.Id id) { return id.value(); }
            public AnalyticsConversation toDomain(ConversationProjection entity) {
                return new AnalyticsConversation(new AnalyticsConversation.Id(entity.getId()),
                        entity.getTitle(), entity.getMessageCount());
            }
            public ConversationProjection toEntity(AnalyticsConversation aggregate) {
                var entity = new ConversationProjection(aggregate.getId().value(), aggregate.title());
                updateEntity(aggregate, entity);
                return entity;
            }
            public void updateEntity(AnalyticsConversation aggregate, ConversationProjection entity) {
                entity.setTitle(aggregate.title());
                entity.setMessageCount(aggregate.messageCount());
            }
        };
        return new JpaAggregateRepositoryAdapter<>(
                new SimpleJpaRepository<>(ConversationProjection.class, em), mapper, em, ConversationProjection.class);
    }

    @Bean
    AggregateRepository<AnalyticsLead, AnalyticsLead.Id> analyticsLeads(EntityManager em) {
        var mapper = new AggregatePersistenceMapper<AnalyticsLead, AnalyticsLead.Id, LeadProjection, String>() {
            public Class<AnalyticsLead.Id> domainIdType() { return AnalyticsLead.Id.class; }
            public String toPersistenceId(AnalyticsLead.Id id) { return id.value(); }
            public AnalyticsLead toDomain(LeadProjection entity) {
                return new AnalyticsLead(new AnalyticsLead.Id(entity.getId()), entity.getName(), entity.getStage());
            }
            public LeadProjection toEntity(AnalyticsLead aggregate) {
                var entity = new LeadProjection(aggregate.getId().value(), aggregate.name());
                updateEntity(aggregate, entity);
                return entity;
            }
            public void updateEntity(AnalyticsLead aggregate, LeadProjection entity) {
                entity.setName(aggregate.name());
                entity.setStage(aggregate.stage());
            }
        };
        return new JpaAggregateRepositoryAdapter<>(
                new SimpleJpaRepository<>(LeadProjection.class, em), mapper, em, LeadProjection.class);
    }

    @Bean
    AggregateRepository<ProcessedAnalyticsEvent, ProcessedAnalyticsEvent.Id> processedAnalyticsEvents(
            EntityManager em) {
        var mapper = new AggregatePersistenceMapper<ProcessedAnalyticsEvent, ProcessedAnalyticsEvent.Id,
                ProcessedEvent, String>() {
            public Class<ProcessedAnalyticsEvent.Id> domainIdType() { return ProcessedAnalyticsEvent.Id.class; }
            public String toPersistenceId(ProcessedAnalyticsEvent.Id id) { return id.value(); }
            public ProcessedAnalyticsEvent toDomain(ProcessedEvent entity) {
                return new ProcessedAnalyticsEvent(new ProcessedAnalyticsEvent.Id(entity.getId()));
            }
            public ProcessedEvent toEntity(ProcessedAnalyticsEvent aggregate) {
                return new ProcessedEvent(aggregate.getId().value());
            }
            public void updateEntity(ProcessedAnalyticsEvent aggregate, ProcessedEvent entity) {}
        };
        return new JpaAggregateRepositoryAdapter<>(
                new SimpleJpaRepository<>(ProcessedEvent.class, em), mapper, em, ProcessedEvent.class);
    }
}
