package com.pmtflow.ledger;

import com.pmtflow.ledger.application.LedgerService;
import com.pmtflow.ledger.domain.EntryType;
import com.pmtflow.ledger.domain.HoldFundsCommand;
import com.pmtflow.ledger.domain.HoldStatus;
import com.pmtflow.ledger.domain.LedgerResult;
import com.pmtflow.ledger.persistence.DistributorBalanceRepository;
import com.pmtflow.ledger.persistence.FundsHoldRepository;
import com.pmtflow.ledger.persistence.LedgerEntry;
import com.pmtflow.ledger.persistence.LedgerEntryRepository;
import com.pmtflow.support.AppPostgresTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

class LedgerServiceTest extends AppPostgresTest {

    @Autowired LedgerService service;
    @Autowired DistributorBalanceRepository balances;
    @Autowired FundsHoldRepository holds;
    @Autowired LedgerEntryRepository entries;

    // ─── hold ──────────────────────────────────────────────────────────

    @Test
    void hold_createsHoldAndDebitsAvailable() {
        var cmd = new HoldFundsCommand("ORD-1", "dist-001", new BigDecimal("50000"), "NGN");
        var result = service.holdFunds(cmd, 1001L);

        assertThat(result).isInstanceOf(LedgerResult.FundsHeld.class);
        var held = (LedgerResult.FundsHeld) result;
        assertThat(held.amount()).isEqualByComparingTo("50000");
        assertThat(held.reservationId()).startsWith("RES-");
        assertThat(held.expiresAt()).isNotNull();

        var balance = balances.findByDistributorIdAndCurrency("dist-001", "NGN").orElseThrow();
        assertThat(balance.getAvailable()).isEqualByComparingTo("50000");
        assertThat(balance.getHeld()).isEqualByComparingTo("50000");

        assertThat(entries.findByOrderReferenceOrderByCreatedAtAsc("ORD-1"))
                .extracting(LedgerEntry::getEntryType)
                .containsExactly(EntryType.HOLD);
    }

    @Test
    void hold_withSameJobKey_isIdempotent() {
        var cmd = new HoldFundsCommand("ORD-1", "dist-001", new BigDecimal("50000"), "NGN");

        var first  = (LedgerResult.FundsHeld) service.holdFunds(cmd, 1001L);
        var second = (LedgerResult.FundsHeld) service.holdFunds(cmd, 1001L);

        // Same reservation, same amount — and critically, the same one hold.
        assertThat(first.reservationId()).isEqualTo(second.reservationId());

        var balance = balances.findByDistributorIdAndCurrency("dist-001", "NGN").orElseThrow();
        assertThat(balance.getAvailable()).isEqualByComparingTo("50000"); // debited once
        assertThat(balance.getHeld()).isEqualByComparingTo("50000");
        assertThat(holds.count()).isEqualTo(1);
        assertThat(entries.findByOrderReferenceOrderByCreatedAtAsc("ORD-1")).hasSize(1);
    }

    @Test
    void hold_insufficientFunds_returnsResult() {
        var cmd = new HoldFundsCommand("ORD-2", "dist-001", new BigDecimal("200000"), "NGN");
        var result = service.holdFunds(cmd, 2002L);

        assertThat(result).isInstanceOf(LedgerResult.InsufficientFunds.class);
        var insufficient = (LedgerResult.InsufficientFunds) result;
        assertThat(insufficient.requested()).isEqualByComparingTo("200000");
        assertThat(insufficient.available()).isEqualByComparingTo("100000");

        var balance = balances.findByDistributorIdAndCurrency("dist-001", "NGN").orElseThrow();
        assertThat(balance.getAvailable()).isEqualByComparingTo("100000");
        assertThat(balance.getHeld()).isEqualByComparingTo("0");
        assertThat(holds.findByJobKey(2002L)).isEmpty();
    }

    // ─── capture ───────────────────────────────────────────────────────

    @Test
    void capture_movesHeldToCaptured() {
        var hold = (LedgerResult.FundsHeld) service.holdFunds(
                new HoldFundsCommand("ORD-3", "dist-001", new BigDecimal("50000"), "NGN"), 3003L);

        var result = service.captureFunds(hold.reservationId());
        assertThat(result).isInstanceOf(LedgerResult.FundsCaptured.class);

        var balance = balances.findByDistributorIdAndCurrency("dist-001", "NGN").orElseThrow();
        assertThat(balance.getAvailable()).isEqualByComparingTo("50000");
        assertThat(balance.getHeld()).isEqualByComparingTo("0");

        assertThat(holds.findByReservationId(hold.reservationId()).orElseThrow().getStatus())
                .isEqualTo(HoldStatus.CAPTURED);
        assertThat(entries.findByOrderReferenceOrderByCreatedAtAsc("ORD-3"))
                .extracting(LedgerEntry::getEntryType)
                .containsExactly(EntryType.HOLD, EntryType.CAPTURE);
    }

    @Test
    void capture_twice_isIdempotent() {
        var hold = (LedgerResult.FundsHeld) service.holdFunds(
                new HoldFundsCommand("ORD-4", "dist-001", new BigDecimal("50000"), "NGN"), 4004L);

        service.captureFunds(hold.reservationId());
        service.captureFunds(hold.reservationId());

        var balance = balances.findByDistributorIdAndCurrency("dist-001", "NGN").orElseThrow();
        assertThat(balance.getAvailable()).isEqualByComparingTo("50000");
        assertThat(balance.getHeld()).isEqualByComparingTo("0");

        // Only two entries — HOLD + one CAPTURE — not three.
        assertThat(entries.findByOrderReferenceOrderByCreatedAtAsc("ORD-4"))
                .extracting(LedgerEntry::getEntryType)
                .containsExactly(EntryType.HOLD, EntryType.CAPTURE);
    }

    // ─── release ───────────────────────────────────────────────────────

    @Test
    void release_returnsFundsToAvailable() {
        var hold = (LedgerResult.FundsHeld) service.holdFunds(
                new HoldFundsCommand("ORD-5", "dist-001", new BigDecimal("50000"), "NGN"), 5005L);

        var result = service.releaseFunds(hold.reservationId(), "STOCK_UNAVAILABLE");
        assertThat(result).isInstanceOf(LedgerResult.FundsReleased.class);

        var balance = balances.findByDistributorIdAndCurrency("dist-001", "NGN").orElseThrow();
        assertThat(balance.getAvailable()).isEqualByComparingTo("100000");
        assertThat(balance.getHeld()).isEqualByComparingTo("0");
        assertThat(entries.findByOrderReferenceOrderByCreatedAtAsc("ORD-5"))
                .extracting(LedgerEntry::getEntryType)
                .containsExactly(EntryType.HOLD, EntryType.RELEASE);
    }

    @Test
    void release_twice_isIdempotent() {
        var hold = (LedgerResult.FundsHeld) service.holdFunds(
                new HoldFundsCommand("ORD-6", "dist-001", new BigDecimal("50000"), "NGN"), 6006L);

        service.releaseFunds(hold.reservationId(), "STOCK_UNAVAILABLE");
        service.releaseFunds(hold.reservationId(), "STOCK_UNAVAILABLE");

        var balance = balances.findByDistributorIdAndCurrency("dist-001", "NGN").orElseThrow();
        assertThat(balance.getAvailable()).isEqualByComparingTo("100000");
        assertThat(balance.getHeld()).isEqualByComparingTo("0");
        assertThat(entries.findByOrderReferenceOrderByCreatedAtAsc("ORD-6"))
                .extracting(LedgerEntry::getEntryType)
                .containsExactly(EntryType.HOLD, EntryType.RELEASE);
    }

    @Test
    void concurrentHolds_onlyOneSucceedsWhenEachNeedsTheFullBalance() throws Exception {
        try (var pool = Executors.newFixedThreadPool(10)) {
            var tasks = new ArrayList<Future<LedgerResult>>();
            for (var i = 0; i < 10; i++) {
                var jobKey = 9_000L + i;
                var reference = "ORD-RACE-" + i;
                tasks.add(pool.submit(() -> service.holdFunds(
                        new HoldFundsCommand(reference, "dist-001", new BigDecimal("100000"), "NGN"),
                        jobKey)));
            }
            var held = 0;
            var rejected = 0;
            for (var task : tasks) {
                var result = task.get();
                if (result instanceof LedgerResult.FundsHeld) {
                    held++;
                } else if (result instanceof LedgerResult.InsufficientFunds) {
                    rejected++;
                }
            }
            assertThat(held).isEqualTo(1);
            assertThat(rejected).isEqualTo(9);
        }

        var balance = balances.findByDistributorIdAndCurrency("dist-001", "NGN").orElseThrow();
        assertThat(balance.getAvailable()).isEqualByComparingTo("0");
        assertThat(balance.getHeld()).isEqualByComparingTo("100000");
        assertThat(holds.count()).isEqualTo(1);
    }
}
