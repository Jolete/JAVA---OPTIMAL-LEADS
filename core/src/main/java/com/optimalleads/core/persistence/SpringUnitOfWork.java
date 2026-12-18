package com.optimalleads.core.persistence;

import com.optimalleads.core.application.port.UnitOfWork;
import com.optimalleads.core.application.AppError;
import io.vavr.control.Either;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

@Component
public class SpringUnitOfWork implements UnitOfWork {
    private final TransactionTemplate transactions;

    public SpringUnitOfWork(TransactionTemplate transactions) {
        this.transactions = transactions;
    }

    @Override
    public <T> T execute(Supplier<T> operation) {
        return transactions.execute(status -> operation.get());
    }

    @Override
    public <T> Either<List<AppError>, T> executeResult(Supplier<Either<List<AppError>, T>> operation) {
        return transactions.execute(status -> {
            Either<List<AppError>, T> result = Objects.requireNonNull(operation.get(), "operation result");
            if (result.isLeft()) {
                status.setRollbackOnly();
            }
            return result;
        });
    }
}
