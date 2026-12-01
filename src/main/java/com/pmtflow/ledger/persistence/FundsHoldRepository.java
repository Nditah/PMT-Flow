package com.pmtflow.ledger.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface FundsHoldRepository extends JpaRepository<FundsHold, Long> {

    /** The idempotency lookup used by every worker. */
    Optional<FundsHold> findByJobKey(Long jobKey);

    Optional<FundsHold> findByReservationId(String reservationId);

    List<FundsHold> findByOrderReference(String orderReference);
}
