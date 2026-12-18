package com.optimalleads.chat.infrastructure.persistence.conversation.mapper;

import com.optimalleads.chat.domain.conversation.Conversation;
import com.optimalleads.chat.domain.conversation.valueobject.ConversationId;
import com.optimalleads.chat.infrastructure.persistence.conversation.entity.ConversationEntity;
import com.optimalleads.core.persistence.AggregatePersistenceMapper;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class ConversationPersistenceMapper
        implements AggregatePersistenceMapper<Conversation, ConversationId, ConversationEntity, String> {
    @Override
    public Class<ConversationId> domainIdType() {
        return ConversationId.class;
    }

    @Override
    public String toPersistenceId(ConversationId id) {
        return id.toString();
    }

    @Override
    public Conversation toDomain(ConversationEntity entity) {
        return Conversation.restore(ConversationId.parse(entity.getId()), entity.getTitle(), entity.getSummary(),
                entity.getMessages());
    }

    @Override
    public ConversationEntity toEntity(Conversation conversation) {
        return new ConversationEntity(conversation.getId().toString(), conversation.getTitle(), conversation.getSummary(),
                conversation.getMessages());
    }

    @Override
    public void updateEntity(Conversation conversation, ConversationEntity entity) {
        entity.update(conversation.getTitle(), conversation.getSummary(), conversation.getMessages());
    }

    @Override
    public Map<String, String> queryFields() {
        return Map.of("title", "title");
    }
}
