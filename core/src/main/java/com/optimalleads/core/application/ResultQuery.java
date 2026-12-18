package com.optimalleads.core.application;

import io.vavr.control.Either;
import java.util.List;

public interface ResultQuery<T> extends Query<Either<List<AppError>, T>>, ResultRequest<T> {
}
