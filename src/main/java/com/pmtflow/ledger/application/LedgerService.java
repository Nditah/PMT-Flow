package com.pmtflow.ledger.application;

import com.pmtflow.ledger.domain.HoldFundsCommand;
import com.pmtflow.ledger.domain.HoldStatus;
import com.pmtflow.ledger.domain.LedgerResult;
import com.pmtflow.ledger.persistence.DistributorBalanceRepository;
import com.pmtflow.ledger.persistence.FundsHold;
import com.pmtflow.ledger.persistence.FundsHoldRepository;
import com.pmtflow.ledger.persistence.LedgerEntry;
import com.pmtflow.ledger.persistence.LedgerEntryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import io.micrometer.observation.annotation.Observed;

import java.time.Duration;

/**
 * The transactional core of the ledger. All three operations are idempotent
 * by construction and return a {@link LedgerResult} describing the outcome.
 *
 * <p>Idempotency keys differ per operation:</p>
 * <ul>
 *   <li>{@code holdFunds} — keyed on the Zeebe {@code jobKey} (unique constraint on {@code funds_hold.job_key}).</li>
 *   <li>{@code captureFunds} / {@code releaseFunds} — keyed on the hold's terminal state.</li>
 * </ul>
 *
 * <p>Business rejections (insufficient funds, already-terminal capture/release)
 * return a result. Programming errors (unknown distributor, unknown
 * reservation) throw. The distinction is deliberate: rejections are modelled
 * paths, errors are bugs.</p>
 */
@Service
public class LedgerService {

    /** Soft TTL advertised to callers; the actual expiry is enforced by the BPMN boundary timer. */
    private static final Duration HOLD_TTL = Duration.ofHours(2);

    private final DistributorBalanceRepository balances;
    private final FundsHoldRepository holds;
    private final LedgerEntryRepository entries;

    public LedgerService(DistributorBalanceRepository balances,
                         FundsHoldRepository holds,
                         LedgerEntryRepository entries) {
        this.balances = balances;
        this.holds = holds;
        this.entries = entries;
    }

    // ─── hold ──────────────────────────────────────────────────────────

    @Observed(name = "ledger.holdFunds")
    @Transactional
    public LedgerResult holdFunds(HoldFundsCommand cmd, long jobKey) {
        // Idempotency: same Zeebe job key → same result, no side effects.
        var existing = holds.findByJobKey(jobKey);
        if (existing.isPresent()) {
            return toFundsHeld(existing.get());
        }

        var balance = balances.lockByDistributorAndCurrency(cmd.distributorId(), cmd.currency())
                .orElseThrow(() -> new IllegalStateException(
                        "No balance for distributor=%s currency=%s"
                                .formatted(cmd.distributorId(), cmd.currency())));

        if (!balance.hasAvailableFor(cmd.amount())) {
            return new LedgerResult.InsufficientFunds(
                    cmd.orderReference(),
                    cmd.amount(),
                    balance.getAvailable(),
                    cmd.currency());
        }

        balance.applyHold(cmd.amount());
        var hold = holds.save(FundsHold.create(jobKey, cmd));
        entries.save(LedgerEntry.forHold(hold));

        return toFundsHeld(hold);
    }

    // ─── capture ───────────────────────────────────────────────────────

    @Observed(name = "ledger.captureFunds")
    @Transactional
    public LedgerResult captureFunds(String reservationId) {
        var hold = holds.findByReservationId(reservationId)
                .orElseThrow(() -> new IllegalStateException(
                        "Unknown reservation " + reservationId));

        // Idempotency: already captured → return the same result.
        if (hold.getStatus() == HoldStatus.CAPTURED) {
            return toFundsCaptured(hold);
        }
        if (hold.getStatus() != HoldStatus.HELD) {
            throw new IllegalStateException(
                    "Cannot capture hold in status " + hold.getStatus()
                            + " (reservation " + reservationId + ")");
        }

        var balance = balances.lockByDistributorAndCurrency(
                        hold.getDistributorId(), hold.getCurrency())
                .orElseThrow(() -> new IllegalStateException(
                        "No balance for distributor=" + hold.getDistributorId()));

        balance.applyCapture(hold.getAmount());
        hold.markCaptured();
        entries.save(LedgerEntry.forCapture(hold));

        return toFundsCaptured(hold);
    }

    // ─── release ───────────────────────────────────────────────────────

    @Observed(name = "ledger.releaseFunds")
    @Transactional
    public LedgerResult releaseFunds(String reservationId, String reason) {
        var hold = holds.findByReservationId(reservationId)
                .orElseThrow(() -> new IllegalStateException(
                        "Unknown reservation " + reservationId));

        if (hold.getStatus() == HoldStatus.RELEASED) {
            return toFundsReleased(hold, reason);
        }
        if (hold.getStatus() != HoldStatus.HELD) {
            throw new IllegalStateException(
                    "Cannot release hold in status " + hold.getStatus()
                            + " (reservation " + reservationId + ")");
        }

        var balance = balances.lockByDistributorAndCurrency(
                        hold.getDistributorId(), hold.getCurrency())
                .orElseThrow(() -> new IllegalStateException(
                        "No balance for distributor=" + hold.getDistributorId()));

        balance.applyRelease(hold.getAmount());
        hold.markReleased();
        entries.save(LedgerEntry.forRelease(hold));

        return toFundsReleased(hold, reason);
    }

    // ─── result mappers ────────────────────────────────────────────────

    private static LedgerResult.FundsHeld toFundsHeld(FundsHold h) {
        return new LedgerResult.FundsHeld(
                h.getOrderReference(),
                h.getReservationId(),
                h.getAmount(),
                h.getCurrency(),
                h.getCreatedAt().plus(HOLD_TTL));
    }

    private static LedgerResult.FundsCaptured toFundsCaptured(FundsHold h) {
        return new LedgerResult.FundsCaptured(
                h.getOrderReference(),
                h.getReservationId(),
                h.getAmount());
    }

    private static LedgerResult.FundsReleased toFundsReleased(FundsHold h, String reason) {
        return new LedgerResult.FundsReleased(
                h.getOrderReference(),
                h.getReservationId(),
                h.getAmount(),
                reason);
    }
}
