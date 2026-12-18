package com.optimalleads.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.optimalleads.core.application.port.UnitOfWork;
import com.optimalleads.core.application.ValidationBehavior;
import com.optimalleads.core.application.Command;
import com.optimalleads.core.application.ResultCommand;
import com.optimalleads.core.application.ResultQuery;
import com.optimalleads.core.application.AppError;
import com.optimalleads.core.application.validation.RequiredText;
import com.optimalleads.core.messaging.EventEnvelope;
import com.optimalleads.core.messaging.persistence.Outbox;
import com.optimalleads.core.messaging.persistence.OutboxEvent;
import com.optimalleads.core.messaging.persistence.OutboxRepository;
import com.optimalleads.core.persistence.SpringUnitOfWork;
import jakarta.validation.constraints.NotBlank;
import io.vavr.control.Either;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.transaction.IllegalTransactionStateException;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:core;MODE=MSSQLServer;DB_CLOSE_DELAY=-1",
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class CoreIntegrationTest {
    @SpringBootConfiguration
    @EnableAutoConfiguration
    @EntityScan(basePackageClasses = OutboxEvent.class)
    @EnableJpaRepositories(basePackageClasses = OutboxRepository.class)
    @Import({Outbox.class, SpringUnitOfWork.class, ValidationBehavior.class})
    static class TestApplication {
    }

    record Request(@NotBlank String name) implements ResultCommand<String> {
    }

    record ResultRequest(@NotBlank String name) implements ResultCommand<String> {
    }

    record BoundedTextRequest(@RequiredText(min = 3, max = 5, requiredMessage = "required",
            lengthMessage = "length") String name) implements ResultCommand<String> {
    }

    @Autowired UnitOfWork unitOfWork;
    @Autowired Outbox outbox;
    @Autowired OutboxRepository repository;
    @Autowired ValidationBehavior validation;

    @BeforeEach
    void clearOutbox() {
        repository.deleteAll();
    }

    @Test
    void outboxParticipatesInUnitOfWorkAndRollsBackOnFailure() {
        EventEnvelope event = EventEnvelope.domain("1", "Created", "correlation", Map.of("name", "test"));
        assertThatThrownBy(() -> unitOfWork.execute(() -> {
            outbox.add(event);
            throw new IllegalStateException("failure");
        })).isInstanceOf(IllegalStateException.class);
        assertThat(repository.count()).isZero();

        unitOfWork.execute(() -> {
            outbox.add(event);
            return null;
        });
        assertThat(repository.count()).isEqualTo(1);
        assertThat(repository.findById(event.eventId()).orElseThrow().getBody())
                .contains("\"event_name\":\"Created\"");
    }

    @Test
    void outboxRejectsWritesWithoutTransaction() {
        EventEnvelope event = EventEnvelope.domain("1", "Created", null, Map.of());
        assertThatThrownBy(() -> outbox.add(event))
                .isInstanceOf(IllegalTransactionStateException.class);
    }

    @Test
    void resultFailureRollsBackWrites() {
        EventEnvelope event = EventEnvelope.domain("1", "Created", "correlation", Map.of("name", "test"));
        var result = unitOfWork.<String>executeResult(() -> {
            outbox.add(event);
            return Either.left(List.of(AppError.notFound("example.not_found", "Not found")));
        });
        assertThat(result.isLeft()).isTrue();
        assertThat(repository.count()).isZero();
    }

    @Test
    void constrainedRequestsReturnTypedValidationResults() {
        var invalid = validation.execute(new Request(" "), () -> {
            throw new AssertionError("Invalid request reached the handler");
        });
        assertThat(invalid.isLeft()).isTrue();
        assertThat(validation.execute(new Request("valid"), () -> Either.right("executed")).get())
                .isEqualTo("executed");
    }

    @Test
    void resultRequestsReturnValidationErrorsWithoutExecutingHandler() {
        var result = validation.execute(new ResultRequest(" "), () -> {
            throw new AssertionError("Invalid request reached the handler");
        });
        assertThat(result.isLeft()).isTrue();
        assertThat(result.getLeft()).singleElement().satisfies(error -> {
            assertThat(error.kind()).isEqualTo(AppError.Kind.VALIDATION);
            assertThat(error.field()).isEqualTo("name");
        });
    }

    @Test
    void requiredTextUsesTheConfiguredBoundsAndMessages() {
        assertThat(validation.execute(new BoundedTextRequest(" "), () -> Either.right("ok")).getLeft())
                .extracting(AppError::description).contains("required");
        assertThat(validation.execute(new BoundedTextRequest("ab"), () -> Either.right("ok")).getLeft())
                .extracting(AppError::description).containsExactly("length");
        assertThat(validation.execute(new BoundedTextRequest("abcdef"), () -> Either.right("ok")).getLeft())
                .extracting(AppError::description).containsExactly("length");
        assertThat(validation.execute(new BoundedTextRequest("abc"), () -> Either.right("ok")).get()).isEqualTo("ok");
        assertThat(validation.execute(new BoundedTextRequest("abcde"), () -> Either.right("ok")).get()).isEqualTo("ok");
    }
}
