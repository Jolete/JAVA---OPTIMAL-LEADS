package com.optimalleads.leads.presentation.http.mapper;

import com.optimalleads.core.mapping.MappingConfig;
import com.optimalleads.leads.domain.lead.Lead;
import com.optimalleads.leads.domain.lead.LeadId;
import com.optimalleads.leads.presentation.http.dto.response.LeadResponse;
import org.mapstruct.Mapper;

@Mapper(config = MappingConfig.class)
public interface LeadMapper {
    LeadResponse toResponse(Lead lead);

    default String map(LeadId id) {
        return id == null ? null : id.toString();
    }
}
