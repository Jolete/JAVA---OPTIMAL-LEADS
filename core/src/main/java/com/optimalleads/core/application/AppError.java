package com.optimalleads.core.application;

import java.util.Objects;

public record AppError(Kind kind, String code, String description) {
    public enum Kind { VALIDATION, NOT_FOUND, CONFLICT, UNEXPECTED }

    public AppError {
        Objects.requireNonNull(kind);
        Objects.requireNonNull(code);
        Objects.requireNonNull(description);
    }

    public static AppError notFound(String code, String description) {
        return new AppError(Kind.NOT_FOUND, code, description);
    }
}
