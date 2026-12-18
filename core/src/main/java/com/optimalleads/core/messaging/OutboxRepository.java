package com.optimalleads.core.messaging;

import java.util.List;
import java.time.Instant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OutboxRepository extends JpaRepository<OutboxEvent, String> {
    List<OutboxEvent> findTop100ByPublishedAtIsNullOrderByCreatedAtAsc();

    @Modifying
    @Query("update OutboxEvent e set e.publishedAt = :publishedAt where e.id = :id and e.publishedAt is null")
    int claimPending(@Param("id") String id, @Param("publishedAt") Instant publishedAt);
}
