package com.optimalleads.chat.presentation.http.controller;

import com.optimalleads.chat.application.service.ChatService;
import com.optimalleads.chat.presentation.http.dto.request.CreateRequest;
import com.optimalleads.chat.presentation.http.dto.request.MessageRequest;
import com.optimalleads.chat.presentation.http.dto.request.UpdateRequest;
import com.optimalleads.chat.presentation.http.dto.response.ConversationResponse;
import com.optimalleads.chat.presentation.http.mapper.ConversationMapper;
import com.optimalleads.core.messaging.OutboxDispatcher;
import com.optimalleads.core.messaging.OutboxRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ChatController {
    private final ChatService service;
    private final ConversationMapper mapper;
    private final OutboxDispatcher dispatcher;
    private final OutboxRepository outbox;
    private final ObjectMapper objectMapper;

    public ChatController(ChatService service, OutboxDispatcher dispatcher, OutboxRepository outbox,
                          ObjectMapper objectMapper, ConversationMapper mapper) {
        this.service = service;
        this.mapper = mapper;
        this.dispatcher = dispatcher;
        this.outbox = outbox;
        this.objectMapper = objectMapper;
    }

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("service", "chat", "status", "ok");
    }

    @PostMapping("/conversations")
    public ConversationResponse create(@RequestBody CreateRequest request) {
        return mapper.toResponse(service.create(mapper.toCommand(request)));
    }

    @PostMapping("/conversations/{id}/messages")
    public ConversationResponse append(@PathVariable String id, @RequestBody MessageRequest request) {
        return mapper.toResponse(service.append(id, request.message(), request.correlationId()));
    }

    @PutMapping("/conversations/{id}")
    public ConversationResponse update(@PathVariable String id, @RequestBody UpdateRequest request) {
        return mapper.toResponse(service.update(id, request.title(), request.summary(), request.messages(),
                request.correlationId()));
    }

    @GetMapping("/conversations/{id}")
    public ConversationResponse get(@PathVariable String id) {
        return mapper.toResponse(service.get(id));
    }

    @GetMapping("/conversations")
    public List<ConversationResponse> list() {
        return service.list().stream().map(mapper::toResponse).toList();
    }

    @DeleteMapping("/conversations/{id}")
    public Map<String, String> delete(@PathVariable String id,
                                      @RequestParam(name = "correlation_id", required = false) String correlationId) {
        service.delete(id, correlationId);
        return Map.of("status", "deleted", "conversation_id", id);
    }

    @GetMapping("/outbox")
    public List<JsonNode> outbox() {
        return outbox.findTop100ByPublishedAtIsNullOrderByCreatedAtAsc().stream().map(event -> {
            try {
                return objectMapper.readTree(event.getBody());
            } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
                throw new IllegalStateException("Invalid stored event", e);
            }
        }).toList();
    }

    @PostMapping("/outbox/flush")
    public Map<String, Integer> flush() {
        return Map.of("published", dispatcher.flush());
    }
}
