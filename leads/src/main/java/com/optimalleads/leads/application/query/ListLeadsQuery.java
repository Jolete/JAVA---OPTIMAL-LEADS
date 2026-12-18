package com.optimalleads.leads.application.query;

import com.optimalleads.core.application.ResultQuery;
import com.optimalleads.leads.domain.lead.Lead;
import java.util.List;

public record ListLeadsQuery(String name, String stage) implements ResultQuery<List<Lead>> {
}
