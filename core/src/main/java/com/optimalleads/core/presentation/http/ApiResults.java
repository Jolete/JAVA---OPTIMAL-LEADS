package com.optimalleads.core.presentation.http;

import com.optimalleads.core.application.AppError;
import io.vavr.control.Either;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

public final class ApiResults {
    private ApiResults() {}

    public static <T> ResponseEntity<?> toResponse(Either<List<AppError>, T> result) {
        return result.fold(errors -> {
            if (errors.isEmpty()) {
                throw new IllegalArgumentException("An error result must contain an error");
            }
            AppError first = errors.getFirst();
            HttpStatus status = switch (first.kind()) {
                case VALIDATION -> HttpStatus.UNPROCESSABLE_ENTITY;
                case NOT_FOUND -> HttpStatus.NOT_FOUND;
                case CONFLICT -> HttpStatus.CONFLICT;
                case UNEXPECTED -> HttpStatus.INTERNAL_SERVER_ERROR;
            };
            return ResponseEntity.status(status).body(Map.of("detail", first.description()));
        }, ResponseEntity::ok);
    }
}
