package com.pmtflow.ledger.domain;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * The exhaustive result of a ledger operation.
 *
 * <p>Every caller uses a pattern-matching {@code switch} to handle all four
 * cases. The compiler enforces exhaustiveness — a new subtype here will
 * force every switch to be updated, which is exactly the safety we want
 * for financial logic.</p>
 */
public sealed interface LedgerResult
        permits LedgerResult.FundsHeld,
                LedgerResult.InsufficientFunds,
                LedgerResult.FundsCaptured,
                LedgerResult.FundsReleased {

    /** The order reference this result belongs to. Always present. */
    String orderReference();

    /** Successful hold. Funds are now reserved; neither available nor captured. */
    record FundsHeld(
            String orderReference,
            String reservationId,
            BigDecimal amount,
            String currency,
            Instant expiresAt
    ) implements LedgerResult {}

    /** Rejection: the distributor does not have enough available balance. */
    record InsufficientFunds(
            String orderReference,
            BigDecimal requested,
            BigDecimal available,
            String currency
    ) implements LedgerResult {}

    /** Successful capture. Held funds have left the ledger. Terminal. */
    record FundsCaptured(
            String orderReference,
            String reservationId,
            BigDecimal amount
    ) implements LedgerResult {}

    /** Successful release. Held funds are available again. Terminal. */
    record FundsReleased(
            String orderReference,
            String reservationId,
            BigDecimal amount,
            String reason
    ) implements LedgerResult {}
}