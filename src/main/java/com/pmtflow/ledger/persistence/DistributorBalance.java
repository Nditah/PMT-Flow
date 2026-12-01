package com.pmtflow.ledger.persistence;

import jakarta.persistence.*;
import java.math.BigDecimal;

/**
 * The prepaid balance of a distributor, per currency.
 *
 * <p>Invariant: {@code available} and {@code held} are never negative, and
 * their sum is the total funds the distributor has placed with PMT. Holding
 * moves value from {@code available} to {@code held}; capturing consumes
 * {@code held}; releasing moves {@code held} back to {@code available}.</p>
 *
 * <p>All mutations flow through the domain methods — there are no setters.
 * Optimistic locking via {@code @Version} protects against lost updates when
 * two workers try to modify the same balance concurrently.</p>
 */
@Entity
@Table(name = "distributor_balance")
public class DistributorBalance {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "distributor_id", nullable = false, length = 64)
    private String distributorId;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal available;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal held;

    @Version
    @Column(nullable = false)
    private Long version;

    /** For JPA only. */
    protected DistributorBalance() {}

    // ─── Domain methods ────────────────────────────────────────────────

    public boolean hasAvailableFor(BigDecimal amount) {
        return available.compareTo(amount) >= 0;
    }

    public void applyHold(BigDecimal amount) {
        if (!hasAvailableFor(amount)) {
            throw new IllegalStateException(
                    "Insufficient available balance: have %s, need %s".formatted(available, amount));
        }
        this.available = available.subtract(amount);
        this.held = held.add(amount);
    }

    public void applyCapture(BigDecimal amount) {
        if (held.compareTo(amount) < 0) {
            throw new IllegalStateException(
                    "Insufficient held balance: have %s, need %s".formatted(held, amount));
        }
        this.held = held.subtract(amount);
    }

    public void applyRelease(BigDecimal amount) {
        if (held.compareTo(amount) < 0) {
            throw new IllegalStateException(
                    "Insufficient held balance: have %s, need %s".formatted(held, amount));
        }
        this.held = held.subtract(amount);
        this.available = available.add(amount);
    }

    // ─── Read-only accessors ───────────────────────────────────────────

    public Long getId()             { return id; }
    public String getDistributorId() { return distributorId; }
    public String getCurrency()      { return currency; }
    public BigDecimal getAvailable() { return available; }
    public BigDecimal getHeld()      { return held; }
    public Long getVersion()         { return version; }
}