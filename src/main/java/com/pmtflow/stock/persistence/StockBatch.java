package com.pmtflow.stock.persistence;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "stock_batch")
public class StockBatch {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "depot_code", nullable = false, length = 16)
    private String depotCode;

    @Column(nullable = false, length = 32)
    private String sku;

    @Column(name = "batch_no", nullable = false, length = 32)
    private String batchNo;

    @Column(nullable = false)
    private Integer quantity;

    protected StockBatch() {}

    public void deduct(int amount) {
        if (this.quantity < amount) {
            throw new IllegalStateException("Insufficient stock to deduct");
        }
        this.quantity -= amount;
    }

    public void add(int amount) {
        this.quantity += amount;
    }

    // Getters
    public Long getId() { return id; }
    public String getDepotCode() { return depotCode; }
    public String getSku() { return sku; }
    public String getBatchNo() { return batchNo; }
    public Integer getQuantity() { return quantity; }
}
