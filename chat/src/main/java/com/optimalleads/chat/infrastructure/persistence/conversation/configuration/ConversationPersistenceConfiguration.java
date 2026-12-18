package com.optimalleads.chat.infrastructure.persistence.conversation.configuration;

import com.optimalleads.chat.domain.conversation.Conversation;
import com.optimalleads.chat.domain.conversation.valueobject.ConversationId;
import com.optimalleads.chat.infrastructure.persistence.conversation.entity.ConversationEntity;
import com.optimalleads.chat.infrastructure.persistence.conversation.mapper.ConversationPersistenceMapper;
import com.optimalleads.core.application.port.AggregateRepository;
import com.optimalleads.core.persistence.JpaAggregateRepositoryAdapter;
import jakarta.persistence.EntityManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.support.JpaRepositoryImplementation;
import org.springframework.data.jpa.repository.support.SimpleJpaRepository;

@Configuration
public class ConversationPersistenceConfiguration {
    @Bean
    JpaRepositoryImplementation<ConversationEntity, String> conversationEntities(EntityManager entityManager) {
        return new SimpleJpaRepository<>(ConversationEntity.class, entityManager);
    }

    @Bean
    AggregateRepository<Conversation, ConversationId> conversationRepository(
            JpaRepositoryImplementation<ConversationEntity, String> entities,
            ConversationPersistenceMapper mapper, EntityManager entityManager) {
        return new JpaAggregateRepositoryAdapter<>(entities, mapper, entityManager, ConversationEntity.class);
    }
}
