package com.optimalleads.leads.infrastructure.persistence.lead.configuration;

import com.optimalleads.core.application.port.AggregateRepository;
import com.optimalleads.core.persistence.JpaAggregateRepositoryAdapter;
import com.optimalleads.leads.domain.lead.Lead;
import com.optimalleads.leads.domain.lead.LeadId;
import com.optimalleads.leads.infrastructure.persistence.lead.entity.LeadEntity;
import com.optimalleads.leads.infrastructure.persistence.lead.mapper.LeadPersistenceMapper;
import jakarta.persistence.EntityManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.support.JpaRepositoryImplementation;
import org.springframework.data.jpa.repository.support.SimpleJpaRepository;

@Configuration
public class LeadPersistenceConfiguration {
    @Bean
    JpaRepositoryImplementation<LeadEntity, String> leadEntityRepository(EntityManager entityManager) {
        return new SimpleJpaRepository<>(LeadEntity.class, entityManager);
    }

    @Bean
    AggregateRepository<Lead, LeadId> leadRepository(JpaRepositoryImplementation<LeadEntity, String> entities,
                                                     LeadPersistenceMapper mapper, EntityManager entityManager) {
        return new JpaAggregateRepositoryAdapter<>(entities, mapper, entityManager, LeadEntity.class);
    }
}
