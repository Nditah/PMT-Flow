package com.pmtflow.stock.application;

import com.pmtflow.stock.persistence.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class StockService {

    private final StockBatchRepository batches;
    private final StockReservationRepository reservations;

    public StockService(StockBatchRepository batches, StockReservationRepository reservations) {
        this.batches = batches;
        this.reservations = reservations;
    }

    @Transactional
    public String reserveStock(String orderRef, String depotCode, String sku, int qty, long jobKey) {
        // 1. Idempotency check
        var existing = reservations.findByJobKey(jobKey);
        if (existing.isPresent()) {
            return existing.get().getBatchNo(); // Already processed
        }

        // 2. Find and lock available batch
        var batch = batches.findAndLockAvailableBatch(depotCode, sku, qty)
                .orElseThrow(() -> new StockUnavailableException("No stock available for " + sku + " at " + depotCode));

        // 3. Deduct and save
        batch.deduct(qty);
        var reservation = reservations.save(StockReservation.create(jobKey, orderRef, batch, qty));
        
        return reservation.getBatchNo();
    }

    /**
     * Returns {@code true} when this call changed a reservation.
     * A retry of an already-released order returns {@code false}.
     */
    @Transactional
    public boolean releaseStock(String orderRef, String reason) {
        var matches = reservations.findByOrderReference(orderRef);
        if (matches.isEmpty()) {
            throw new IllegalStateException("No stock reservation for " + orderRef);
        }

        var changed = false;
        for (var reservation : matches) {
            if ("RELEASED".equals(reservation.getStatus())) {
                continue;
            }
            var batch = batches.findAndLockBatch(
                            reservation.getDepotCode(), reservation.getSku(), reservation.getBatchNo())
                    .orElseThrow(() -> new IllegalStateException(
                            "Original batch not found for " + orderRef));
            batch.add(reservation.getQuantity());
            reservation.markReleased();
            changed = true;
        }
        return changed;
    }

    public static class StockUnavailableException extends RuntimeException {
        public StockUnavailableException(String message) { super(message); }
    }
}
