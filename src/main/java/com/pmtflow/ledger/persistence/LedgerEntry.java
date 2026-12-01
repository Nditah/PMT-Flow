package com.pmtflow.ledger.persistence;

import com.pmtflow.ledger.domain.EntryType;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * An append-only posting in the double-entry ledger.
 *
 * <p>Every balance mutation produces exactly one entry of the corresponding
 * type. Entries are never updated or deleted — corrections happen by adding
 * an offsetting entry.</p>
 */
@Entity
@Table(name = "ledger_entry")
public class LedgerEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "distributor_id", nullable = false, length = 64)
    private String distributorId;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(name = "entry_type", nullable = false, length = 16)
    private EntryType entryType;

    @Column(name = "order_reference", nullable = false, length = 64)
    private String orderReference;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected LedgerEntry() {}

    public static LedgerEntry of(String distributorId, String currency, BigDecimal amount,
                                 EntryType type, String orderReference) {
        var e = new LedgerEntry();
        e.distributorId = distributorId;
        e.currency = currency;
        e.amount = amount;
        e.entryType = type;
        e.orderReference = orderReference;
        e.createdAt = Instant.now();
        return e;
    }

    public static LedgerEntry forHold(FundsHold hold) {
        return of(hold.getDistributorId(), hold.getCurrency(), hold.getAmount(),
                  EntryType.HOLD, hold.getOrderReference());
    }

    public static LedgerEntry forCapture(FundsHold hold) {
        return of(hold.getDistributorId(), hold.getCurrency(), hold.getAmount(),
                  EntryType.CAPTURE, hold.getOrderReference());
    }

    public static LedgerEntry forRelease(FundsHold hold) {
        return of(hold.getDistributorId(), hold.getCurrency(), hold.getAmount(),
                  EntryType.RELEASE, hold.getOrderReference());
    }

    // Accessors
    public Long getId()              { return id; }
    public String getDistributorId() { return distributorId; }
    public String getCurrency()      { return currency; }
    public BigDecimal getAmount()    { return amount; }
    public EntryType getEntryType()  { return entryType; }
    public String getOrderReference(){ return orderReference; }
    public Instant getCreatedAt()    { return createdAt; }
}