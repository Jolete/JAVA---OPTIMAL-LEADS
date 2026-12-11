package com.optimalleads.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.optimalleads.core.application.UnitOfWork;
import com.optimalleads.core.application.ValidationBehavior;
import com.optimalleads.core.application.Command;
import com.optimalleads.core.messaging.EventEnvelope;
import com.optimalleads.core.messaging.Outbox;
import com.optimalleads.core.messaging.OutboxEvent;
import com.optimalleads.core.messaging.OutboxRepository;
import com.optimalleads.core.persistence.SpringUnitOfWork;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.constraints.NotBlank;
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

    record Request(@NotBlank String name) implements Command<String> {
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
    void validationDoesNotExecuteInvalidRequests() {
        assertThatThrownBy(() -> validation.execute(new Request(" "), () -> "executed"))
                .isInstanceOf(ConstraintViolationException.class);
        assertThat(validation.execute(new Request("valid"), () -> "executed"))
                .isEqualTo("executed");
    }
}
