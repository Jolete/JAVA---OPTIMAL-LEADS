package com.optimalleads.core.application;

import io.vavr.control.Either;
import java.util.List;

public interface ResultCommand<T> extends Command<Either<List<AppError>, T>>, ResultRequest<T> {
}
