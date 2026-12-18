package com.optimalleads.core.presentation.http;

import com.optimalleads.core.application.AppError;
import jakarta.validation.ConstraintViolationException;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.ObjectError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class ApiExceptionHandler {
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<?> validation(ConstraintViolationException exception) {
        List<AppError> errors = exception.getConstraintViolations().stream()
                .map(violation -> new AppError(AppError.Kind.VALIDATION,
                        violation.getConstraintDescriptor().getAnnotation().annotationType().getSimpleName(),
                        violation.getMessage(), violation.getPropertyPath().toString()))
                .sorted(Comparator.comparing(AppError::field).thenComparing(AppError::code))
                .toList();
        return ApiResults.toErrorResponse(errors);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<?> invalidRequest(MethodArgumentNotValidException exception) {
        List<AppError> errors = exception.getBindingResult().getAllErrors().stream()
                .map(ApiExceptionHandler::toAppError)
                .sorted(Comparator.comparing(AppError::field, Comparator.nullsFirst(String::compareTo))
                        .thenComparing(AppError::code))
                .toList();
        return ApiResults.toErrorResponse(errors);
    }

    private static AppError toAppError(ObjectError error) {
        String field = error instanceof org.springframework.validation.FieldError fieldError
                ? fieldError.getField() : null;
        return new AppError(AppError.Kind.VALIDATION,
                Objects.requireNonNullElse(error.getCode(), "Invalid"),
                Objects.requireNonNullElse(error.getDefaultMessage(), "Invalid request"),
                field);
    }
}
