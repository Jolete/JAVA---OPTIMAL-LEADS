package com.optimalleads.leads.presentation.http.controller;

import an.awesome.pipelinr.Pipeline;
import com.optimalleads.leads.presentation.http.mapper.LeadRequestMapper;
import com.optimalleads.leads.presentation.http.dto.request.CreateRequest;
import com.optimalleads.leads.presentation.http.dto.request.InternalRequest;
import com.optimalleads.leads.presentation.http.dto.request.StageRequest;
import com.optimalleads.leads.presentation.http.dto.request.UpdateRequest;
import com.optimalleads.leads.presentation.http.dto.response.LeadResponse;
import com.optimalleads.leads.presentation.http.mapper.LeadMapper;
import com.optimalleads.core.presentation.http.ApiResults;
import java.util.List;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class LeadController {
    private final Pipeline pipeline;
    private final LeadMapper mapper;
    private final LeadRequestMapper requestMapper;

    public LeadController(Pipeline pipeline, LeadMapper mapper, LeadRequestMapper requestMapper) {
        this.pipeline = pipeline;
        this.mapper = mapper;
        this.requestMapper = requestMapper;
    }

    @GetMapping("/health")
    public Map<String, String> health() { return Map.of("service", "leads", "status", "ok"); }

    @PostMapping("/leads")
    public ResponseEntity<?> create(@RequestBody CreateRequest request) {
        return ApiResults.toStructuredResponse(
                pipeline.send(requestMapper.toCommand(request)).map(mapper::toResponse));
    }

    @PostMapping("/internal/leads/from-conversation")
    public ResponseEntity<?> createFromConversation(@RequestBody InternalRequest request) {
        return ApiResults.toStructuredResponse(
                pipeline.send(requestMapper.toCommand(request)).map(mapper::toResponse));
    }

    @PostMapping("/leads/{id}/stage")
    public ResponseEntity<?> stage(@PathVariable String id, @RequestBody StageRequest request) {
        return ApiResults.toStructuredResponse(
                pipeline.send(requestMapper.toCommand(id, request)).map(mapper::toResponse));
    }

    @GetMapping("/leads/{id}")
    public ResponseEntity<?> get(@PathVariable String id) {
        return ApiResults.toStructuredResponse(pipeline.send(requestMapper.toGetQuery(id)).map(mapper::toResponse));
    }

    @GetMapping("/leads")
    public ResponseEntity<?> list(@RequestParam(required = false) String name,
                                  @RequestParam(required = false) String stage) {
        return ApiResults.toStructuredResponse(pipeline.send(requestMapper.toListQuery(name, stage)).map(leads -> leads.stream()
                .map(mapper::toResponse).toList()));
    }

    @PutMapping("/leads/{id}")
    public ResponseEntity<?> update(@PathVariable String id, @RequestBody UpdateRequest request) {
        return ApiResults.toStructuredResponse(
                pipeline.send(requestMapper.toCommand(id, request)).map(mapper::toResponse));
    }

    @DeleteMapping("/leads/{id}")
    public ResponseEntity<?> delete(@PathVariable String id,
                                    @RequestParam(name = "correlation_id", required = false) String correlationId) {
        return ApiResults.toStructuredResponse(
                pipeline.send(requestMapper.toDeleteCommand(id, correlationId))
                        .map(ignored -> Map.of("status", "deleted", "lead_id", id)));
    }
}
