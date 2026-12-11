package com.optimalleads.leads.presentation.http.controller;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.optimalleads.leads.application.service.LeadService;
import com.optimalleads.leads.presentation.http.dto.request.CreateRequest;
import com.optimalleads.leads.presentation.http.dto.request.InternalRequest;
import com.optimalleads.leads.presentation.http.dto.request.StageRequest;
import com.optimalleads.leads.presentation.http.dto.request.UpdateRequest;
import com.optimalleads.leads.presentation.http.dto.response.LeadResponse;
import com.optimalleads.leads.presentation.http.mapper.LeadMapper;
import com.optimalleads.core.messaging.OutboxDispatcher;
import com.optimalleads.core.messaging.OutboxRepository;
import com.optimalleads.core.presentation.http.ApiResults;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class LeadController {
    private final LeadService service;
    private final LeadMapper mapper;
    private final OutboxDispatcher dispatcher;
    private final OutboxRepository outbox;
    private final ObjectMapper objectMapper;

    public LeadController(LeadService service, OutboxDispatcher dispatcher, OutboxRepository outbox,
                          ObjectMapper objectMapper, LeadMapper mapper) {
        this.service = service;
        this.mapper = mapper;
        this.dispatcher = dispatcher;
        this.outbox = outbox;
        this.objectMapper = objectMapper;
    }

    @GetMapping("/health")
    public Map<String, String> health() { return Map.of("service", "leads", "status", "ok"); }

    @PostMapping("/leads")
    public LeadResponse create(@RequestBody CreateRequest request) {
        return mapper.toResponse(service.create(request.name(), request.correlationId(), null));
    }

    @PostMapping("/internal/leads/from-conversation")
    public LeadResponse createFromConversation(@RequestBody InternalRequest request) {
        if (request.conversationId() == null || request.conversationId().isBlank()
                || request.title() == null || request.title().isBlank()) {
            throw new IllegalArgumentException("Conversation ID and title are required");
        }
        String title = request.title().trim();
        if (title.length() > 100) {
            throw new IllegalArgumentException("Conversation title cannot exceed 100 characters");
        }
        return mapper.toResponse(service.create("Lead from conversation: " + title,
                request.correlationId(), request.conversationId()));
    }

    @PostMapping("/leads/{id}/stage")
    public LeadResponse stage(@PathVariable String id, @RequestBody StageRequest request) {
        return mapper.toResponse(service.changeStage(id, request.stage(), request.correlationId()));
    }

    @GetMapping("/leads/{id}")
    public ResponseEntity<?> get(@PathVariable String id) {
        return ApiResults.toResponse(service.find(id).map(mapper::toResponse));
    }

    @GetMapping("/leads")
    public List<LeadResponse> list(@RequestParam(required = false) String name,
                                   @RequestParam(required = false) String stage) {
        return service.list(name, stage).stream().map(mapper::toResponse).toList();
    }

    @PutMapping("/leads/{id}")
    public LeadResponse update(@PathVariable String id, @RequestBody UpdateRequest request) {
        return mapper.toResponse(service.update(id, request.name(), request.stage(), request.notes(),
                request.correlationId()));
    }

    @DeleteMapping("/leads/{id}")
    public Map<String, String> delete(@PathVariable String id,
                                      @RequestParam(name = "correlation_id", required = false) String correlationId) {
        service.delete(id, correlationId);
        return Map.of("status", "deleted", "lead_id", id);
    }

    @GetMapping("/outbox")
    public List<JsonNode> outbox() {
        return outbox.findTop100ByPublishedAtIsNullOrderByCreatedAtAsc().stream().map(event -> {
            try {
                return objectMapper.readTree(event.getBody());
            } catch (JsonProcessingException e) {
                throw new IllegalStateException("Invalid stored event", e);
            }
        }).toList();
    }

    @PostMapping("/outbox/flush")
    public Map<String, Integer> flush() { return Map.of("published", dispatcher.flush()); }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.UNPROCESSABLE_ENTITY)
    public Map<String, String> invalid(IllegalArgumentException exception) {
        return Map.of("detail", exception.getMessage());
    }
}
