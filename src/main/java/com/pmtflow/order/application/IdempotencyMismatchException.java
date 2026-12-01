package com.pmtflow.order.application;

public class IdempotencyMismatchException extends RuntimeException {

    public IdempotencyMismatchException(String idempotencyKey) {
        super("Idempotency-Key '" + idempotencyKey + "' was already used with a different request body");
    }
}
