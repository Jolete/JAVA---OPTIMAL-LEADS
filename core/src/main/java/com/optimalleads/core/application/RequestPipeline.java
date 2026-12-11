package com.optimalleads.core.application;

import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;
import org.springframework.stereotype.Component;

@Component
public class RequestPipeline {
    private final List<PipelineBehavior> behaviors;

    public RequestPipeline(List<PipelineBehavior> behaviors) {
        this.behaviors = List.copyOf(behaviors);
    }

    public <R> R execute(Request<R> request, Supplier<R> handler) {
        Objects.requireNonNull(request, "request");
        Supplier<R> next = Objects.requireNonNull(handler, "handler");
        for (int i = behaviors.size() - 1; i >= 0; i--) {
            PipelineBehavior behavior = behaviors.get(i);
            Supplier<R> following = next;
            next = () -> behavior.execute(request, following);
        }
        return next.get();
    }
}
