package com.optimalleads.core.messaging.persistence;

import com.optimalleads.core.application.port.OutboxOperations;
import com.optimalleads.core.messaging.OutboxDispatcher;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class JpaOutboxOperations implements OutboxOperations {
    private final OutboxRepository repository;
    private final OutboxDispatcher dispatcher;

    public JpaOutboxOperations(OutboxRepository repository, OutboxDispatcher dispatcher) {
        this.repository = repository;
        this.dispatcher = dispatcher;
    }

    @Override
    public List<String> pending() {
        return repository.findTop100ByPublishedAtIsNullOrderByCreatedAtAsc().stream()
                .map(OutboxEvent::getBody).toList();
    }

    @Override
    public int flush() {
        return dispatcher.flush();
    }
}
