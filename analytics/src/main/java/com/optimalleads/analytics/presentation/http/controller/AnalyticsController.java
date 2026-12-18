package com.optimalleads.analytics.presentation.http.controller;

import an.awesome.pipelinr.Pipeline;
import com.optimalleads.analytics.presentation.http.dto.request.AnalyticsEventRequest;
import com.optimalleads.analytics.presentation.http.dto.response.AnalyticsSnapshotResponse;
import com.optimalleads.analytics.presentation.http.mapper.AnalyticsHttpMapper;
import com.optimalleads.core.presentation.http.ApiResults;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AnalyticsController {
    private final Pipeline pipeline;
    private final AnalyticsHttpMapper mapper;
    public AnalyticsController(Pipeline pipeline, AnalyticsHttpMapper mapper) {
        this.pipeline = pipeline;
        this.mapper = mapper;
    }

    @GetMapping("/health")
    public Map<String, String> health() { return Map.of("service", "analytics", "status", "ok"); }

    @PostMapping({"/ingest", "/internal/events"})
    public ResponseEntity<?> ingest(@RequestBody AnalyticsEventRequest request) {
        return ApiResults.toStructuredResponse(pipeline.send(mapper.toCommand(request))
                .map(ignored -> Map.of("status", "ingested")));
    }

    @GetMapping({"/snapshot", "/"})
    public ResponseEntity<?> snapshot() {
        return ApiResults.toStructuredResponse(
                pipeline.send(mapper.toSnapshotQuery()).map(mapper::toResponse));
    }
}
