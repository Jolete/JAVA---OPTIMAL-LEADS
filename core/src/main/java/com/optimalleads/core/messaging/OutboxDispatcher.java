package com.optimalleads.core.messaging;

import com.optimalleads.core.application.UnitOfWork;
import org.springframework.stereotype.Component;

@Component
public class OutboxDispatcher {
    private final OutboxRepository repository;
    private final UnitOfWork unitOfWork;
    private final MessagePublisher publisher;

    public OutboxDispatcher(OutboxRepository repository, UnitOfWork unitOfWork, MessagePublisher publisher) {
        this.repository = repository;
        this.unitOfWork = unitOfWork;
        this.publisher = publisher;
    }

    public synchronized int flush() {
        return unitOfWork.execute(() -> {
            var events = repository.findTop100ByPublishedAtIsNullOrderByCreatedAtAsc();
            for (OutboxEvent event : events) {
                publisher.publish(event.getAggregateId(), event.getBody());
                event.markPublished();
            }
            return events.size();
        });
    }
}
