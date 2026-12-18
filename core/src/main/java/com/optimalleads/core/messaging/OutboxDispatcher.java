package com.optimalleads.core.messaging;

import com.optimalleads.core.application.port.UnitOfWork;
import com.optimalleads.core.messaging.persistence.OutboxEvent;
import com.optimalleads.core.messaging.persistence.OutboxRepository;
import com.optimalleads.core.messaging.port.MessagePublisher;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Publishes pending outbox messages. When atomic claims are enabled, concurrent
 * dispatchers cannot claim the same entry in committed transactions.
 * Publication remains at least once if a transaction fails after sending.
 */
@Component
public class OutboxDispatcher {
    private final OutboxRepository repository;
    private final UnitOfWork unitOfWork;
    private final MessagePublisher publisher;
    private final boolean atomicClaim;

    public OutboxDispatcher(OutboxRepository repository, UnitOfWork unitOfWork, MessagePublisher publisher,
                            @Value("${optimalleads.outbox.atomic-claim:false}") boolean atomicClaim) {
        this.repository = repository;
        this.unitOfWork = unitOfWork;
        this.publisher = publisher;
        this.atomicClaim = atomicClaim;
    }

    public synchronized int flush() {
        return unitOfWork.execute(() -> {
            var events = repository.findTop100ByPublishedAtIsNullOrderByCreatedAtAsc();
            int published = 0;
            for (OutboxEvent event : events) {
                // The conditional update holds the row lock until the transaction ends.
                if (atomicClaim && repository.claimPending(event.getId(), Instant.now()) == 0) {
                    continue;
                }
                publisher.publish(event.getAggregateId(), event.getBody());
                event.markPublished();
                published++;
            }
            return published;
        });
    }
}
