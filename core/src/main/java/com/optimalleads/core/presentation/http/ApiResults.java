package com.optimalleads.core.presentation.http;

import com.optimalleads.core.application.AppError;
import io.vavr.control.Either;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class ApiResults {
    private static final Logger log = LoggerFactory.getLogger(ApiResults.class);
    private ApiResults() {}

    public record FieldError(String field, String code, String message) {}
    public record ValidationError(String detail, List<FieldError> errors) {}
    public record ResourceError(String code, String detail) {}

    public static <T> ResponseEntity<?> toStructuredResponse(Either<List<AppError>, T> result) {
        return result.fold(ApiResults::toErrorResponse, ResponseEntity::ok);
    }

    public static ResponseEntity<?> toErrorResponse(List<AppError> errors) {
        return toStructuredError(errors);
    }

    private static ResponseEntity<?> toStructuredError(List<AppError> errors) {
        if (errors.isEmpty()) {
            throw new IllegalArgumentException("An error result must contain an error");
        }
        AppError first = errors.getFirst();
        if (errors.stream().anyMatch(error -> error.kind() != first.kind())) {
            throw new IllegalArgumentException("An error result cannot mix error kinds");
        }
        return switch (first.kind()) {
            case VALIDATION -> {
                List<FieldError> fields = errors.stream()
                        .sorted(Comparator.comparing(AppError::field, Comparator.nullsFirst(String::compareTo))
                                .thenComparing(AppError::code))
                        .map(error -> new FieldError(error.field(), error.code(), error.description())).toList();
                String detail = fields.stream().map(error -> error.field() == null
                                ? error.message() : error.field() + ": " + error.message())
                        .collect(Collectors.joining(", "));
                yield ResponseEntity.unprocessableEntity().body(new ValidationError(detail, fields));
            }
            case NOT_FOUND -> ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(new ResourceError(first.code(), first.description()));
            case CONFLICT -> ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(new ResourceError(first.code(), first.description()));
            case UNEXPECTED -> {
                log.error("Unexpected application error {}: {}", first.code(), first.description());
                yield ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                        .body(new ResourceError(first.code(), "An unexpected error occurred"));
            }
        };
    }
}
