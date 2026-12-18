package com.optimalleads.core.application.port;

import com.optimalleads.core.application.AppError;
import io.vavr.control.Either;
import java.util.List;
import java.util.function.Supplier;

/** Executes application work within a transaction, independent of its implementation. */
public interface UnitOfWork {
    <T> T execute(Supplier<T> operation);

    <T> Either<List<AppError>, T> executeResult(Supplier<Either<List<AppError>, T>> operation);
}
