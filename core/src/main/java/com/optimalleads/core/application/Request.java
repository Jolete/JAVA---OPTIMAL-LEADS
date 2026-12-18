package com.optimalleads.core.application;

import jakarta.validation.ConstraintViolation;
import java.util.Set;

public interface Request<R> extends an.awesome.pipelinr.Command<R> {
    R validationFailure(Set<? extends ConstraintViolation<?>> violations);
}
