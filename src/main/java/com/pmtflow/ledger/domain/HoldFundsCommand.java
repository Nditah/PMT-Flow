package com.pmtflow.ledger.domain;

import java.math.BigDecimal;

/**
 * Command to hold funds against a distributor's prepaid balance.
 *
 * Immutable. Constructed from Zeebe process variables (Phase 3) or
 * from tests (Phase 1). Never carries the jobKey — that is supplied
 * separately to the service so the domain stays decoupled from Zeebe.
 */
public record HoldFundsCommand(
        String orderReference,
        String distributorId,
        BigDecimal amount,
        String currency
) {
    public HoldFundsCommand {
        if (orderReference == null || orderReference.isBlank())
            throw new IllegalArgumentException("orderReference is required");
        if (distributorId == null || distributorId.isBlank())
            throw new IllegalArgumentException("distributorId is required");
        if (amount == null || amount.signum() <= 0)
            throw new IllegalArgumentException("amount must be positive");
        if (currency == null || currency.length() != 3)
            throw new IllegalArgumentException("currency must be a 3-letter code");
    }
}