package com.optimalleads.core.application;

import an.awesome.pipelinr.Command;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(0)
public class LoggingBehavior implements Command.Middleware {
    private static final Logger log = LoggerFactory.getLogger(LoggingBehavior.class);

    @Override
    public <R, C extends Command<R>> R invoke(C command, Next<R> next) {
        if (!(command instanceof Request<?>)) {
            return next.invoke();
        }
        String operation = command.getClass().getSimpleName();
        long start = System.nanoTime();
        log.info("Handling {}", operation);
        try {
            R result = next.invoke();
            log.info("Handled {} in {} ms", operation, (System.nanoTime() - start) / 1_000_000);
            return result;
        } catch (RuntimeException exception) {
            log.error("Failed {} in {} ms", operation, (System.nanoTime() - start) / 1_000_000, exception);
            throw exception;
        }
    }
}
