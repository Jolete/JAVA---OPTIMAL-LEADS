package com.optimalleads.core.application;

import io.vavr.control.Either;
import jakarta.validation.ConstraintViolation;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

public interface ResultRequest<T> extends Request<Either<List<AppError>, T>> {
    default Either<List<AppError>, T> validationFailure(Set<? extends ConstraintViolation<?>> violations) {
        List<AppError> errors = violations.stream()
                .map(violation -> new AppError(AppError.Kind.VALIDATION,
                        violation.getConstraintDescriptor().getAnnotation().annotationType().getSimpleName(),
                        violation.getMessage(), violation.getPropertyPath().toString()))
                .sorted(Comparator.comparing(AppError::field).thenComparing(AppError::code))
                .toList();
        return Either.left(errors);
    }
}
