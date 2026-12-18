package com.optimalleads.leads.application.query;

import com.optimalleads.core.application.ResultQuery;
import com.optimalleads.core.application.validation.RequiredUuid;
import com.optimalleads.leads.domain.lead.Lead;

public record GetLeadQuery(@RequiredUuid String id) implements ResultQuery<Lead> {
}
