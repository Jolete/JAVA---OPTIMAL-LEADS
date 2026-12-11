package com.optimalleads.saga.infrastructure.persistence.configuration;

import com.optimalleads.core.application.port.AggregateRepository;
import com.optimalleads.core.persistence.AggregatePersistenceMapper;
import com.optimalleads.core.persistence.JpaAggregateRepositoryAdapter;
import com.optimalleads.saga.domain.SagaProgress;
import com.optimalleads.saga.infrastructure.persistence.entity.SagaEvent;
import jakarta.persistence.EntityManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.support.SimpleJpaRepository;

@Configuration
public class SagaPersistenceConfiguration {
    @Bean
    AggregateRepository<SagaProgress, SagaProgress.Id> sagaProgress(EntityManager em) {
        var mapper = new AggregatePersistenceMapper<SagaProgress, SagaProgress.Id, SagaEvent, String>() {
            public Class<SagaProgress.Id> domainIdType() { return SagaProgress.Id.class; }
            public String toPersistenceId(SagaProgress.Id id) { return id.value(); }
            public SagaProgress toDomain(SagaEvent entity) {
                return new SagaProgress(new SagaProgress.Id(entity.getId()), entity.getEventName(),
                        entity.getCorrelationId(), entity.getStatus(), entity.getLastError());
            }
            public SagaEvent toEntity(SagaProgress aggregate) {
                var entity = new SagaEvent(aggregate.getId().value(), aggregate.eventName(),
                        aggregate.correlationId());
                updateEntity(aggregate, entity);
                return entity;
            }
            public void updateEntity(SagaProgress aggregate, SagaEvent entity) {
                entity.setStatus(aggregate.status(), aggregate.lastError());
            }
        };
        return new JpaAggregateRepositoryAdapter<>(
                new SimpleJpaRepository<>(SagaEvent.class, em), mapper, em, SagaEvent.class);
    }
}
