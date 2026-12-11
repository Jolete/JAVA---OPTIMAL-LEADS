package com.optimalleads.core.application;

import java.util.function.Supplier;

public interface UnitOfWork {
    <T> T execute(Supplier<T> operation);
}
