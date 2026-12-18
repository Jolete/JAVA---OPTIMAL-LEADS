package com.optimalleads.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.optimalleads.core.application.PipelineBehavior;
import com.optimalleads.core.application.Query;
import com.optimalleads.core.application.Request;
import com.optimalleads.core.application.RequestPipeline;
import com.optimalleads.core.application.ResultQuery;
import io.vavr.control.Either;
import java.util.Set;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;

class RequestPipelineTest {
    record Read() implements ResultQuery<String> {}

    @Test
    void wrapsHandlerInRegisteredOrder() {
        List<String> calls = new ArrayList<>();
        RequestPipeline pipeline = new RequestPipeline(List.of(
                recordingBehavior("first", calls), recordingBehavior("second", calls)));

        assertThat(pipeline.execute(new Read(), () -> {
            calls.add("handler");
            return Either.right("result");
        }).get()).isEqualTo("result");
        assertThat(calls).containsExactly("first before", "second before", "handler",
                "second after", "first after");
    }

    @Test
    void propagatesBehaviorFailureWithoutRunningHandler() {
        List<String> calls = new ArrayList<>();
        PipelineBehavior rejecting = new PipelineBehavior() {
            @Override
            public <R> R execute(Request<R> request, Supplier<R> next) {
                throw new IllegalStateException("rejected");
            }
        };
        RequestPipeline pipeline = new RequestPipeline(List.of(rejecting));

        assertThatThrownBy(() -> pipeline.execute(new Read(), () -> {
            calls.add("handler");
            return Either.right("result");
        })).isInstanceOf(IllegalStateException.class).hasMessage("rejected");
        assertThat(calls).isEmpty();
    }

    private PipelineBehavior recordingBehavior(String name, List<String> calls) {
        return new PipelineBehavior() {
            @Override
            public <R> R execute(Request<R> request, Supplier<R> next) {
                calls.add(name + " before");
                R result = next.get();
                calls.add(name + " after");
                return result;
            }
        };
    }
}
