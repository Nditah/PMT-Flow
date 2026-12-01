package com.pmtflow.stock.persistence;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface StockBatchRepository extends JpaRepository<StockBatch, Long> {
    
    // Finds a batch with enough quantity and locks it for update
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select b from StockBatch b
            where b.depotCode = :depotCode
              and b.sku = :sku
              and b.quantity >= :quantity
            order by b.batchNo asc
            """)
    Optional<StockBatch> findAndLockAvailableBatch(
            @Param("depotCode") String depotCode,
            @Param("sku") String sku,
            @Param("quantity") int quantity);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select b from StockBatch b
            where b.depotCode = :depotCode
              and b.sku = :sku
              and b.batchNo = :batchNo
            """)
    Optional<StockBatch> findAndLockBatch(
            @Param("depotCode") String depotCode,
            @Param("sku") String sku,
            @Param("batchNo") String batchNo);
}
