package com.optimalleads.leads.infrastructure.persistence.lead.mapper;

import com.optimalleads.core.persistence.AggregatePersistenceMapper;
import com.optimalleads.leads.domain.lead.Lead;
import com.optimalleads.leads.domain.lead.LeadId;
import com.optimalleads.leads.infrastructure.persistence.lead.entity.LeadEntity;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class LeadPersistenceMapper implements AggregatePersistenceMapper<Lead, LeadId, LeadEntity, String> {
    @Override
    public Class<LeadId> domainIdType() {
        return LeadId.class;
    }

    @Override
    public String toPersistenceId(LeadId id) {
        return id.toString();
    }

    @Override
    public Lead toDomain(LeadEntity entity) {
        return Lead.restore(LeadId.parse(entity.getId()), entity.getName(), entity.getStage(),
                entity.getConversationId(), entity.getNotes());
    }

    @Override
    public LeadEntity toEntity(Lead lead) {
        return new LeadEntity(lead.getId().toString(), lead.getName(), lead.getStage(), lead.getConversationId(),
                lead.getNotes());
    }

    @Override
    public void updateEntity(Lead lead, LeadEntity entity) {
        entity.update(lead.getName(), lead.getStage(), lead.getConversationId(), lead.getNotes());
    }

    @Override
    public Map<String, String> queryFields() {
        return Map.of("name", "name", "stage", "stage");
    }

    @Override
    public Map<String, String> queryAssociations() {
        return Map.of("notes", "notes");
    }
}
