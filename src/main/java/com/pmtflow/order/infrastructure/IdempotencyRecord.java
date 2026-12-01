package com.pmtflow.order.infrastructure;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "idempotency_record")
public class IdempotencyRecord {

    @Id
    @Column(name = "idempotency_key", length = 64)
    private String idempotencyKey;

    @Column(name = "process_instance_key")
    private Long processInstanceKey;

    @Column(name = "order_reference", nullable = false, length = 64)
    private String orderReference;

    @Column(name = "request_fingerprint", length = 64)
    private String requestFingerprint;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected IdempotencyRecord() {}

    public IdempotencyRecord(String idempotencyKey, Long processInstanceKey, String orderReference, String requestFingerprint) {
        this.idempotencyKey = idempotencyKey;
        this.processInstanceKey = processInstanceKey;
        this.orderReference = orderReference;
        this.requestFingerprint = requestFingerprint;
        this.createdAt = Instant.now();
    }

    public void attach(long processInstanceKey) {
        this.processInstanceKey = processInstanceKey;
    }

    public String getIdempotencyKey() { return idempotencyKey; }
    public Long getProcessInstanceKey() { return processInstanceKey; }
    public String getOrderReference() { return orderReference; }
    public String getRequestFingerprint() { return requestFingerprint; }
}
