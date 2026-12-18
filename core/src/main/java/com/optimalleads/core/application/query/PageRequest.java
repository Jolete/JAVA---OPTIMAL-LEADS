package com.optimalleads.core.application.query;

import java.util.Objects;

public record PageRequest(int page, int size, String sortBy, Direction direction) {
    public enum Direction { ASC, DESC }

    public PageRequest(int page, int size) {
        this(page, size, "id", Direction.ASC);
    }

    public PageRequest {
        if (page < 0 || size < 1) {
            throw new IllegalArgumentException("Page must be non-negative and size must be positive");
        }
        if (sortBy == null || sortBy.isBlank()) {
            throw new IllegalArgumentException("A sort field is required");
        }
        Objects.requireNonNull(direction, "direction");
    }
}
