package com.optimalleads.core.application;

import an.awesome.pipelinr.Command;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.util.Set;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(100)
public class ValidationBehavior implements Command.Middleware {
    private final Validator validator;

    public ValidationBehavior(Validator validator) {
        this.validator = validator;
    }

    @Override
    public <R, C extends Command<R>> R invoke(C command, Next<R> next) {
        if (!(command instanceof Request<?> request)) {
            return next.invoke();
        }
        return validate(request, next);
    }

    @SuppressWarnings("unchecked")
    private <R> R validate(Request<?> untypedRequest, Next<R> next) {
        Request<R> request = (Request<R>) untypedRequest;
        Set<ConstraintViolation<Request<R>>> violations = validator.validate(request);
        if (!violations.isEmpty()) {
            return request.validationFailure(violations);
        }
        return next.invoke();
    }
}
