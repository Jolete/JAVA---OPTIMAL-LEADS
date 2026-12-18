package com.optimalleads.core.presentation.http;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.optimalleads.core.application.OutboxService;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class OutboxController {
    private final OutboxService service;
    private final ObjectMapper objectMapper;

    public OutboxController(OutboxService service, ObjectMapper objectMapper) {
        this.service = service;
        this.objectMapper = objectMapper;
    }

    @GetMapping("/outbox")
    public List<JsonNode> pending() {
        return service.pending().stream().map(body -> {
            try {
                return objectMapper.readTree(body);
            } catch (JsonProcessingException e) {
                throw new IllegalStateException("Invalid stored event", e);
            }
        }).toList();
    }

    @PostMapping("/outbox/flush")
    public Map<String, Integer> flush() {
        return Map.of("published", service.flush());
    }
}
