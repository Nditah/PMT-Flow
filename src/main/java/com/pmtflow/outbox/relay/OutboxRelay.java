package com.pmtflow.outbox.relay;

import com.pmtflow.outbox.persistence.OutboxEventRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@ConditionalOnProperty(name = "pmt.outbox.relay.enabled", havingValue = "true", matchIfMissing = true)
public class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);
    private static final String TOPIC = "pmt-flow-events";

    private final OutboxEventRepository repository;
    private final KafkaTemplate<String, String> kafkaTemplate;

    public OutboxRelay(OutboxEventRepository repository, KafkaTemplate<String, String> kafkaTemplate) {
        this.repository = repository;
        this.kafkaTemplate = kafkaTemplate;
    }

    @Scheduled(fixedDelay = 1000) // Run every second
    @Transactional
    public void publishEvents() {
        var pendingEvents = repository.findTop50ByPublishedAtIsNullOrderByCreatedAtAsc();
        
        if (pendingEvents.isEmpty()) {
            return;
        }

        log.info("Publishing {} outbox events to Kafka", pendingEvents.size());

        for (var event : pendingEvents) {
            try {
                // Send synchronously to maintain order and ensure success before marking published
                kafkaTemplate.send(TOPIC, event.getAggregateId(), event.getPayload()).get();
                event.markPublished();
                repository.save(event);
            } catch (Exception e) {
                log.error("Failed to publish event {}", event.getId(), e);
                break; // Stop processing to prevent out-of-order events
            }
        }
    }
}
