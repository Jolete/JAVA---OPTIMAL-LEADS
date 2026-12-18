package com.optimalleads.core.messaging.persistence;

import java.util.List;
import java.time.Instant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Persists outbox entries and selects or claims entries awaiting publication. */
public interface OutboxRepository extends JpaRepository<OutboxEvent, String> {
    List<OutboxEvent> findTop100ByPublishedAtIsNullOrderByCreatedAtAsc();

    /**
     * Claims a pending entry in the current transaction.
     *
     * @return the number of entries claimed: one if successful, otherwise zero
     */
    @Modifying
    @Query("update OutboxEvent e set e.publishedAt = :publishedAt where e.id = :id and e.publishedAt is null")
    int claimPending(@Param("id") String id, @Param("publishedAt") Instant publishedAt);
}
