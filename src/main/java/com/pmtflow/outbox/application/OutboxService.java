package com.pmtflow.outbox.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pmtflow.outbox.persistence.OutboxEvent;
import com.pmtflow.outbox.persistence.OutboxEventRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OutboxService {

    private final OutboxEventRepository repository;
    private final ObjectMapper objectMapper;

    public OutboxService(OutboxEventRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    /**
     * MANDATORY propagation ensures this method is ALWAYS called from within
     * an existing transaction. If it's called without a transaction, it throws an exception.
     * This guarantees the event and the domain state are committed atomically.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void append(String aggregateId, String eventType, Object payload) {
        if (repository.existsByAggregateIdAndEventType(aggregateId, eventType)) {
            return;
        }
        try {
            String jsonPayload = objectMapper.writeValueAsString(payload);
            repository.save(new OutboxEvent(aggregateId, eventType, jsonPayload));
        } catch (JsonProcessingException e) {
            throw new RuntimeException("Failed to serialize outbox event payload", e);
        }
    }
}
