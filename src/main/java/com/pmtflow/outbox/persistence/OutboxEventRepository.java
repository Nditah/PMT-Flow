package com.pmtflow.outbox.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, Long> {
    // Fetches a batch of unpublished events, ordered by creation time
    List<OutboxEvent> findTop50ByPublishedAtIsNullOrderByCreatedAtAsc();

    boolean existsByAggregateIdAndEventType(String aggregateId, String eventType);
}
