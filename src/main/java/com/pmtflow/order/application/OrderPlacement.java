package com.pmtflow.order.application;

import com.pmtflow.order.domain.OrderResponse;
import com.pmtflow.order.domain.PlaceOrderRequest;
import com.pmtflow.order.infrastructure.IdempotencyRecord;
import com.pmtflow.order.infrastructure.IdempotencyRecordRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

/**
 * Transaction boundary for order placement. Kept separate from
 * {@link OrderService} so the proxy applies and a unique-key race can
 * be handled outside the rolled-back transaction.
 */
@Service
public class OrderPlacement {

    private static final Logger log = LoggerFactory.getLogger(OrderPlacement.class);

    private final IdempotencyRecordRepository idempotency;
    private final OrderProcess processes;

    public OrderPlacement(IdempotencyRecordRepository idempotency, OrderProcess processes) {
        this.idempotency = idempotency;
        this.processes = processes;
    }

    @Transactional
    public OrderResponse start(String idempotencyKey, PlaceOrderRequest request) {
        var fingerprint = OrderService.fingerprint(request);
        var existing = idempotency.findById(idempotencyKey).orElse(null);
        if (existing != null) {
            return toResponse(existing, fingerprint);
        }

        var orderReference = "ORD-" + UUID.randomUUID().toString().substring(0, 8);
        idempotency.saveAndFlush(new IdempotencyRecord(idempotencyKey, null, orderReference, fingerprint));

        long processInstanceKey = processes.startOrder(orderReference, request);
        idempotency.getReferenceById(idempotencyKey).attach(processInstanceKey);
        log.info("Accepted order {} for Idempotency-Key {}", orderReference, idempotencyKey);
        return new OrderResponse(processInstanceKey, orderReference);
    }

    @Transactional(readOnly = true)
    public OrderResponse replay(String idempotencyKey, String fingerprint) {
        var existing = idempotency.findById(idempotencyKey)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.CONFLICT, "Idempotency-Key is in progress"));
        return toResponse(existing, fingerprint);
    }

    private static OrderResponse toResponse(IdempotencyRecord record, String fingerprint) {
        if (record.getRequestFingerprint() != null && !record.getRequestFingerprint().equals(fingerprint)) {
            throw new IdempotencyMismatchException(record.getIdempotencyKey());
        }
        if (record.getProcessInstanceKey() == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Idempotency-Key is in progress");
        }
        return new OrderResponse(record.getProcessInstanceKey(), record.getOrderReference());
    }
}
