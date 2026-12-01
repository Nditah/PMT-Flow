package com.pmtflow.ledger.persistence;

import com.pmtflow.ledger.domain.HoldFundsCommand;
import com.pmtflow.ledger.domain.HoldStatus;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * A single reservation of funds against a distributor balance.
 *
 * <p>The {@code jobKey} column is the idempotency anchor: it carries the
 * Zeebe job key, and the unique constraint on it means a duplicate worker
 * invocation does not create a second hold.</p>
 */
@Entity
@Table(name = "funds_hold")
public class FundsHold {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "reservation_id", nullable = false, unique = true, length = 64)
    private String reservationId;

    @Column(name = "job_key", nullable = false, unique = true)
    private Long jobKey;

    @Column(name = "order_reference", nullable = false, length = 64)
    private String orderReference;

    @Column(name = "distributor_id", nullable = false, length = 64)
    private String distributorId;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private HoldStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected FundsHold() {}

    /** Factory — the only way to create a HELD reservation. */
    public static FundsHold create(Long jobKey, HoldFundsCommand cmd) {
        var hold = new FundsHold();
        hold.reservationId = "RES-" + UUID.randomUUID();
        hold.jobKey = jobKey;
        hold.orderReference = cmd.orderReference();
        hold.distributorId = cmd.distributorId();
        hold.currency = cmd.currency();
        hold.amount = cmd.amount();
        hold.status = HoldStatus.HELD;
        hold.createdAt = Instant.now();
        return hold;
    }

    // ─── State transitions ─────────────────────────────────────────────

    public void markCaptured() {
        if (status != HoldStatus.HELD) {
            throw new IllegalStateException(
                    "Cannot capture hold in status " + status + " (reservation " + reservationId + ")");
        }
        this.status = HoldStatus.CAPTURED;
    }

    public void markReleased() {
        if (status != HoldStatus.HELD) {
            throw new IllegalStateException(
                    "Cannot release hold in status " + status + " (reservation " + reservationId + ")");
        }
        this.status = HoldStatus.RELEASED;
    }

    public boolean isHeld() { return status == HoldStatus.HELD; }

    // ─── Accessors ─────────────────────────────────────────────────────

    public Long getId()             { return id; }
    public String getReservationId() { return reservationId; }
    public Long getJobKey()         { return jobKey; }
    public String getOrderReference() { return orderReference; }
    public String getDistributorId() { return distributorId; }
    public String getCurrency()      { return currency; }
    public BigDecimal getAmount()    { return amount; }
    public HoldStatus getStatus()    { return status; }
    public Instant getCreatedAt()    { return createdAt; }
}