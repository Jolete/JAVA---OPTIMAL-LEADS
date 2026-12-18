package com.optimalleads.analytics.presentation.http.controller;

import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class OutboxController {
    @GetMapping("/outbox")
    public List<Object> outbox() {
        return List.of();
    }

    @PostMapping("/outbox/flush")
    public Map<String, Integer> flush() {
        return Map.of("published", 0);
    }
}
