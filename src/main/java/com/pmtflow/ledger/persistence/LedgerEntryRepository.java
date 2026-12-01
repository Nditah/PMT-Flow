package com.pmtflow.ledger.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface LedgerEntryRepository extends JpaRepository<LedgerEntry, Long> {

    /** Ordered audit trail for one order — used by tests and the demo. */
    List<LedgerEntry> findByOrderReferenceOrderByCreatedAtAsc(String orderReference);

    List<LedgerEntry> findByDistributorIdOrderByCreatedAtAsc(String distributorId);
}
