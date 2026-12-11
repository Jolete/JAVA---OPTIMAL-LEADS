package com.optimalleads.saga;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.optimalleads.core.messaging.EventEnvelope;
import com.optimalleads.saga.application.port.SagaGateway;
import com.optimalleads.saga.application.service.SagaOrchestrator;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:saga;MODE=MSSQLServer;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.kafka.listener.auto-startup=false",
        "spring.rabbitmq.listener.simple.auto-startup=false",
        "spring.rabbitmq.username=test",
        "spring.rabbitmq.password=test"
})
class SagaIntegrationTest {
    @Autowired SagaOrchestrator saga;
    @Autowired JdbcTemplate jdbc;
    @MockitoBean SagaGateway gateway;

    @Test
    void completedEventIsNotDispatchedTwice() {
        EventEnvelope event = EventEnvelope.domain("c1", "ConversationCreated", "flow",
                Map.of("conversation_id", "c1", "title", "Test"));
        saga.handle(event);
        saga.handle(event);
        assertThat(status(event)).isEqualTo("completed");
        verify(gateway).ingest(event);
        verify(gateway).createLead("c1", "Test", "flow");
    }

    @Test
    void failedEventCanBeRetried() {
        EventEnvelope event = EventEnvelope.domain("c2", "ConversationCreated", "flow2",
                Map.of("conversation_id", "c2", "title", "Retry"));
        doThrow(new IllegalStateException("offline")).doNothing()
                .when(gateway).createLead("c2", "Retry", "flow2");
        assertThatThrownBy(() -> saga.handle(event)).isInstanceOf(IllegalStateException.class);
        assertThat(status(event)).isEqualTo("failed");
        assertThat(jdbc.queryForObject("select last_error from saga_events where id = ?",
                String.class, event.eventId())).contains("offline");
        saga.handle(event);
        assertThat(status(event)).isEqualTo("completed");
        assertThat(jdbc.queryForObject("select last_error from saga_events where id = ?",
                String.class, event.eventId())).isNull();
        verify(gateway, times(2)).ingest(event);
        verify(gateway, times(2)).createLead("c2", "Retry", "flow2");
    }

    private String status(EventEnvelope event) {
        return jdbc.queryForObject("select status from saga_events where id = ?", String.class, event.eventId());
    }
}
