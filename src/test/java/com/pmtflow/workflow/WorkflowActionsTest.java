package com.pmtflow.workflow;

import com.pmtflow.ledger.domain.HoldFundsCommand;
import com.pmtflow.ledger.domain.LedgerResult;
import com.pmtflow.support.AppPostgresTest;
import com.pmtflow.workflow.application.WorkflowActions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class WorkflowActionsTest extends AppPostgresTest {

    @Autowired WorkflowActions actions;

    @Test
    void holdWritesTheOutboxRowInTheSameTransaction() {
        var result = actions.holdFunds(
                new HoldFundsCommand("ORD-OUT", "dist-001", new BigDecimal("1500"), "NGN"), 42L);

        assertThat(result).isInstanceOf(LedgerResult.FundsHeld.class);
        var events = jdbc.queryForList(
                "SELECT event_type FROM outbox_event WHERE aggregate_id = 'ORD-OUT' ORDER BY id",
                String.class);
        assertThat(events).containsExactly("DistributorBalanceHeld");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM funds_hold WHERE job_key = 42", Integer.class))
                .isEqualTo(1);
    }

    @Test
    void replayingTheSameJobDoesNotWriteASecondEvent() {
        var command = new HoldFundsCommand("ORD-OUT-2", "dist-001", new BigDecimal("1500"), "NGN");
        actions.holdFunds(command, 43L);
        actions.holdFunds(command, 43L);

        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM outbox_event WHERE aggregate_id = 'ORD-OUT-2'", Integer.class))
                .isEqualTo(1);
    }

    @Test
    void releaseStockIsIdempotentAndRestoresTheBatch() {
        actions.reserveStock("ORD-STK", "APAPA", "SAE-15W40", 10, 77L);
        assertThat(jdbc.queryForObject(
                "SELECT quantity FROM stock_batch WHERE sku = 'SAE-15W40'", Integer.class))
                .isEqualTo(990);

        actions.releaseStock("ORD-STK", "COMPENSATION");
        actions.releaseStock("ORD-STK", "COMPENSATION");

        assertThat(jdbc.queryForObject(
                "SELECT quantity FROM stock_batch WHERE sku = 'SAE-15W40'", Integer.class))
                .isEqualTo(1000);
        assertThat(jdbc.queryForList(
                "SELECT event_type FROM outbox_event WHERE aggregate_id = 'ORD-STK' ORDER BY id",
                String.class))
                .containsExactly("StockReserved", "StockReleased");
    }
}
