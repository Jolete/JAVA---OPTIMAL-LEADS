package com.optimalleads.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import an.awesome.pipelinr.Command;
import an.awesome.pipelinr.Pipeline;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.optimalleads.core.application.AppError;
import com.optimalleads.core.application.LoggingBehavior;
import com.optimalleads.core.application.ResultCommand;
import com.optimalleads.core.application.ValidationBehavior;
import com.optimalleads.core.application.mediator.PipelinrConfiguration;
import io.vavr.control.Either;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

@SpringJUnitConfig(RequestPipelineTest.Config.class)
class RequestPipelineTest {
    record Request(@NotBlank String value) implements ResultCommand<String> {}
    record PlainCommand() implements Command<String> {}

    @Configuration
    @Import({PipelinrConfiguration.class, LoggingBehavior.class, ValidationBehavior.class})
    static class Config {
        @Bean
        LocalValidatorFactoryBean validator() {
            return new LocalValidatorFactoryBean();
        }

        @Bean
        RequestHandler requestHandler() {
            return new RequestHandler();
        }
    }

    static class RequestHandler implements Command.Handler<Request, Either<List<AppError>, String>> {
        int calls;

        @Override
        public Either<List<AppError>, String> handle(Request request) {
            calls++;
            if (request.value().equals("fail")) {
                throw new IllegalStateException("handler failed");
            }
            return Either.right(request.value());
        }
    }

    @Autowired Pipeline pipeline;
    @Autowired RequestHandler handler;
    @Autowired LoggingBehavior logging;
    @Autowired ValidationBehavior validation;
    Logger logger;
    ListAppender<ILoggingEvent> appender;

    @BeforeEach
    void captureLogs() {
        handler.calls = 0;
        logger = (Logger) LoggerFactory.getLogger(LoggingBehavior.class);
        appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
    }

    @AfterEach
    void stopCapturingLogs() {
        logger.detachAppender(appender);
        appender.stop();
    }

    @Test
    void logsValidationFailureWithoutExecutingHandler() {
        var result = pipeline.send(new Request(" "));
        assertThat(result.getLeft()).singleElement().satisfies(error -> {
            assertThat(error.kind()).isEqualTo(AppError.Kind.VALIDATION);
            assertThat(error.field()).isEqualTo("value");
        });
        assertThat(handler.calls).isZero();
        assertThat(appender.list).hasSize(2);
        assertThat(appender.list.get(0).getFormattedMessage()).isEqualTo("Handling Request");
        assertThat(appender.list.get(1).getFormattedMessage()).startsWith("Handled Request in ");
    }

    @Test
    void validRequestExecutesHandlerAndLogsCompletion() {
        assertThat(pipeline.send(new Request("valid")).get()).isEqualTo("valid");
        assertThat(handler.calls).isEqualTo(1);
        assertThat(appender.list).extracting(ILoggingEvent::getFormattedMessage)
                .hasSize(2).first().isEqualTo("Handling Request");
        assertThat(appender.list.get(1).getFormattedMessage()).startsWith("Handled Request in ");
    }

    @Test
    void logsAndPropagatesHandlerExceptions() {
        assertThatThrownBy(() -> pipeline.send(new Request("fail")))
                .isInstanceOf(IllegalStateException.class).hasMessage("handler failed");
        assertThat(handler.calls).isEqualTo(1);
        assertThat(appender.list).hasSize(2);
        assertThat(appender.list.get(1).getFormattedMessage()).startsWith("Failed Request in ");
    }

    @Test
    void otherPipelinrCommandsPassThroughWithoutLoggingOrValidation() {
        String result = logging.invoke(new PlainCommand(),
                () -> validation.invoke(new PlainCommand(), () -> "handled"));
        assertThat(result).isEqualTo("handled");
        assertThat(appender.list).isEmpty();
    }
}
