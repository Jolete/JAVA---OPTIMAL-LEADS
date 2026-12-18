package com.optimalleads.chat.presentation.http.controller;

import an.awesome.pipelinr.Pipeline;
import com.optimalleads.chat.presentation.http.dto.request.CreateRequest;
import com.optimalleads.chat.presentation.http.dto.request.MessageRequest;
import com.optimalleads.chat.presentation.http.dto.request.UpdateRequest;
import com.optimalleads.chat.presentation.http.dto.response.ConversationResponse;
import com.optimalleads.chat.presentation.http.dto.response.ConversationPageResponse;
import com.optimalleads.chat.presentation.http.mapper.ConversationMapper;
import com.optimalleads.chat.presentation.http.mapper.ConversationRequestMapper;
import com.optimalleads.core.presentation.http.ApiResults;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import java.util.Map;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.http.ResponseEntity;

@RestController
public class ChatController {
    private final Pipeline pipeline;
    private final ConversationMapper mapper;
    private final ConversationRequestMapper requestMapper;

    public ChatController(Pipeline pipeline, ConversationMapper mapper, ConversationRequestMapper requestMapper) {
        this.pipeline = pipeline;
        this.mapper = mapper;
        this.requestMapper = requestMapper;
    }

    @PostMapping("/conversations")
    @ApiResponse(responseCode = "200", description = "Conversation created",
            content = @Content(schema = @Schema(implementation = ConversationResponse.class)))
    public ResponseEntity<?> create(@RequestBody CreateRequest request) {
        return ApiResults.toStructuredResponse(pipeline.send(requestMapper.toCommand(request)).map(mapper::toResponse));
    }

    @PostMapping("/conversations/{id}/messages")
    @ApiResponse(responseCode = "200", description = "Message appended",
            content = @Content(schema = @Schema(implementation = ConversationResponse.class)))
    public ResponseEntity<?> append(@PathVariable String id, @RequestBody MessageRequest request) {
        return ApiResults.toStructuredResponse(
                pipeline.send(requestMapper.toAppendCommand(id, request)).map(mapper::toResponse));
    }

    @PutMapping("/conversations/{id}")
    @ApiResponse(responseCode = "200", description = "Conversation updated",
            content = @Content(schema = @Schema(implementation = ConversationResponse.class)))
    public ResponseEntity<?> update(@PathVariable String id, @RequestBody UpdateRequest request) {
        return ApiResults.toStructuredResponse(
                pipeline.send(requestMapper.toUpdateCommand(id, request)).map(mapper::toResponse));
    }

    @GetMapping("/conversations/{id}")
    @ApiResponse(responseCode = "200", description = "Conversation found",
            content = @Content(schema = @Schema(implementation = ConversationResponse.class)))
    public ResponseEntity<?> get(@PathVariable String id) {
        return ApiResults.toStructuredResponse(pipeline.send(requestMapper.toGetQuery(id)).map(mapper::toResponse));
    }

    @GetMapping("/conversations")
    @ApiResponse(responseCode = "200", description = "Conversations",
            content = @Content(array = @ArraySchema(schema = @Schema(implementation = ConversationResponse.class))))
    public ResponseEntity<?> list() {
        return ApiResults.toStructuredResponse(pipeline.send(requestMapper.toListQuery())
                .map(conversations -> conversations.stream().map(mapper::toResponse).toList()));
    }

    @GetMapping("/conversations/page")
    @ApiResponse(responseCode = "200", description = "Page of conversations",
            content = @Content(schema = @Schema(implementation = ConversationPageResponse.class)))
    public ResponseEntity<?> page(@RequestParam(defaultValue = "0") int page,
                                                 @RequestParam(defaultValue = "20") int size,
                                                 @RequestParam(defaultValue = "id") String sort,
                                                 @RequestParam(defaultValue = "asc") String direction) {
        var result = pipeline.send(requestMapper.toPageQuery(page, size, sort, direction));
        return ApiResults.toStructuredResponse(result.map(value -> new ConversationPageResponse(
                value.items().stream().map(mapper::toResponse).toList(),
                value.total(), value.page(), value.size())));
    }

    @DeleteMapping("/conversations/{id}")
    @ApiResponse(responseCode = "200", description = "Conversation deleted",
            content = @Content(schema = @Schema(implementation = Map.class)))
    public ResponseEntity<?> delete(@PathVariable String id,
                                      @RequestParam(name = "correlation_id", required = false) String correlationId) {
        return ApiResults.toStructuredResponse(pipeline.send(requestMapper.toDeleteCommand(id, correlationId))
                .map(ignored -> Map.of("status", "deleted", "conversation_id", id)));
    }

}
