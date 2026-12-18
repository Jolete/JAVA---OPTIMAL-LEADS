package com.optimalleads.core.application;

import java.util.Objects;

public record AppError(Kind kind, String code, String description, String field) {
    public enum Kind { VALIDATION, NOT_FOUND, CONFLICT, UNEXPECTED }

    public AppError {
        Objects.requireNonNull(kind);
        Objects.requireNonNull(code);
        Objects.requireNonNull(description);
    }

    public AppError(Kind kind, String code, String description) {
        this(kind, code, description, null);
    }

    public static AppError notFound(String code, String description) {
        return new AppError(Kind.NOT_FOUND, code, description);
    }
}
