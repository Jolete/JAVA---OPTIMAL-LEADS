package com.optimalleads.core.application;

import java.util.function.Supplier;

public interface PipelineBehavior {
    <R> R execute(Request<R> request, Supplier<R> next);
}
