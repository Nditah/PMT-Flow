package com.pmtflow.ledger.persistence;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface DistributorBalanceRepository extends JpaRepository<DistributorBalance, Long> {

    Optional<DistributorBalance> findByDistributorIdAndCurrency(String distributorId, String currency);

    /**
     * Acquires a pessimistic row-level lock (SELECT ... FOR UPDATE) on the
     * balance row for the duration of the transaction. Serializes concurrent
     * holds against the same distributor and currency.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select b from DistributorBalance b
            where b.distributorId = :distributorId
              and b.currency = :currency
            """)
    Optional<DistributorBalance> lockByDistributorAndCurrency(
            @Param("distributorId") String distributorId,
            @Param("currency") String currency);
}
