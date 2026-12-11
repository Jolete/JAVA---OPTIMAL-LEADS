package com.optimalleads.leads.presentation.http.dto.response;

import java.util.List;

public record LeadResponse(String id, String name, String stage, List<String> notes) {
}
