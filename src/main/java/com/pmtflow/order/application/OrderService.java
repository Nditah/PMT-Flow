package com.pmtflow.order.application;

import com.pmtflow.order.domain.OrderResponse;
import com.pmtflow.order.domain.PlaceOrderRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Places an order exactly once per Idempotency-Key.
 *
 * <p>The key is inserted in the same transaction that starts the process.
 * A concurrent duplicate blocks on the primary key, loses the insert, and
 * reads the winner. If the process start fails, the transaction rolls back
 * and the key can be reused.</p>
 */
@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private final OrderPlacement placement;

    public OrderService(OrderPlacement placement) {
        this.placement = placement;
    }

    public OrderResponse place(String idempotencyKey, PlaceOrderRequest request) {
        try {
            return placement.start(idempotencyKey, request);
        } catch (DataIntegrityViolationException ex) {
            log.info("Idempotency-Key {} lost the insert race; returning the stored order", idempotencyKey);
            return placement.replay(idempotencyKey, fingerprint(request));
        }
    }

    static String fingerprint(PlaceOrderRequest request) {
        var canonical = String.join("|",
                request.distributorId(),
                request.amount().toPlainString(),
                request.currency(),
                request.depotCode(),
                request.sku(),
                Integer.toString(request.quantity()));
        try {
            var digest = MessageDigest.getInstance("SHA-256").digest(canonical.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is not available", ex);
        }
    }
}
