package com.optimalleads.analytics.presentation.http.controller;

import com.optimalleads.analytics.application.service.AnalyticsService;
import com.optimalleads.analytics.presentation.http.dto.request.AnalyticsEventRequest;
import com.optimalleads.analytics.presentation.http.dto.response.AnalyticsSnapshotResponse;
import com.optimalleads.analytics.presentation.http.mapper.AnalyticsHttpMapper;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AnalyticsController {
    private final AnalyticsService service;
    private final AnalyticsHttpMapper mapper;
    public AnalyticsController(AnalyticsService service, AnalyticsHttpMapper mapper) {
        this.service = service;
        this.mapper = mapper;
    }

    @GetMapping("/health")
    public Map<String, String> health() { return Map.of("service", "analytics", "status", "ok"); }

    @PostMapping({"/ingest", "/internal/events"})
    public Map<String, String> ingest(@RequestBody AnalyticsEventRequest request) {
        service.ingest(mapper.toEventEnvelope(request));
        return Map.of("status", "ingested");
    }

    @GetMapping({"/snapshot", "/"})
    public AnalyticsSnapshotResponse snapshot() { return mapper.toResponse(service.snapshot()); }

    @GetMapping("/outbox")
    public List<Object> outbox() { return List.of(); }

    @PostMapping("/outbox/flush")
    public Map<String, Integer> flush() { return Map.of("published", 0); }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.UNPROCESSABLE_ENTITY)
    public Map<String, String> invalid(IllegalArgumentException exception) {
        return Map.of("detail", exception.getMessage());
    }
}
