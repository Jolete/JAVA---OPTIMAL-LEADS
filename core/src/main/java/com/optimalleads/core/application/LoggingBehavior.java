package com.optimalleads.core.application;

import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(0)
public class LoggingBehavior implements PipelineBehavior {
    private static final Logger log = LoggerFactory.getLogger(LoggingBehavior.class);

    @Override
    public <R> R execute(Request<R> request, Supplier<R> next) {
        String operation = request.getClass().getSimpleName();
        long start = System.nanoTime();
        log.info("Handling {}", operation);
        try {
            R result = next.get();
            log.info("Handled {} in {} ms", operation, (System.nanoTime() - start) / 1_000_000);
            return result;
        } catch (RuntimeException exception) {
            log.error("Failed {} in {} ms", operation, (System.nanoTime() - start) / 1_000_000, exception);
            throw exception;
        }
    }
}
