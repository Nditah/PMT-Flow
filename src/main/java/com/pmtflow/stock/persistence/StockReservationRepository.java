package com.pmtflow.stock.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface StockReservationRepository extends JpaRepository<StockReservation, Long> {
    Optional<StockReservation> findByJobKey(Long jobKey);
    List<StockReservation> findByOrderReference(String orderReference);
}
