package com.optimalleads.core.application.mediator;

import an.awesome.pipelinr.Command;
import com.optimalleads.core.application.Request;
import com.optimalleads.core.application.RequestPipeline;
import org.springframework.stereotype.Component;

@Component
public class RequestPipelineMiddleware implements Command.Middleware {
    private final RequestPipeline requestPipeline;

    public RequestPipelineMiddleware(RequestPipeline requestPipeline) {
        this.requestPipeline = requestPipeline;
    }

    @Override
    public <R, C extends Command<R>> R invoke(C command, Next<R> next) {
        if (command instanceof Request<?> request) {
            return execute(request, next);
        }
        return next.invoke();
    }

    @SuppressWarnings("unchecked")
    private <R> R execute(Request<?> request, Next<R> next) {
        return requestPipeline.execute((Request<R>) request, next::invoke);
    }
}
