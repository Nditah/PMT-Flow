package com.pmtflow.stock.persistence;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "stock_reservation")
public class StockReservation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "job_key", nullable = false, unique = true)
    private Long jobKey;

    @Column(name = "order_reference", nullable = false, length = 64)
    private String orderReference;

    @Column(name = "depot_code", nullable = false, length = 16)
    private String depotCode;

    @Column(nullable = false, length = 32)
    private String sku;

    @Column(name = "batch_no", nullable = false, length = 32)
    private String batchNo;

    @Column(nullable = false)
    private Integer quantity;

    @Column(nullable = false, length = 16)
    private String status; // RESERVED, RELEASED

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected StockReservation() {}

    public static StockReservation create(Long jobKey, String orderRef, StockBatch batch, int qty) {
        var r = new StockReservation();
        r.jobKey = jobKey;
        r.orderReference = orderRef;
        r.depotCode = batch.getDepotCode();
        r.sku = batch.getSku();
        r.batchNo = batch.getBatchNo();
        r.quantity = qty;
        r.status = "RESERVED";
        r.createdAt = Instant.now();
        return r;
    }

    public void markReleased() {
        this.status = "RELEASED";
    }

    // Getters
    public Long getId() { return id; }
    public Long getJobKey() { return jobKey; }
    public String getOrderReference() { return orderReference; }
    public String getDepotCode() { return depotCode; }
    public String getSku() { return sku; }
    public String getBatchNo() { return batchNo; }
    public Integer getQuantity() { return quantity; }
    public String getStatus() { return status; }
}
