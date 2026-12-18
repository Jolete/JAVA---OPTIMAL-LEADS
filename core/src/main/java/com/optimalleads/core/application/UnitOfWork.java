package com.optimalleads.core.application;

import io.vavr.control.Either;
import java.util.List;
import java.util.function.Supplier;

public interface UnitOfWork {
    <T> T execute(Supplier<T> operation);

    <T> Either<List<AppError>, T> executeResult(Supplier<Either<List<AppError>, T>> operation);
}
