package com.pmtflow.workflow.application;

import com.pmtflow.ledger.application.LedgerService;
import com.pmtflow.ledger.domain.HoldFundsCommand;
import com.pmtflow.ledger.domain.LedgerResult;
import com.pmtflow.outbox.application.OutboxService;
import com.pmtflow.stock.application.StockService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

/**
 * One transaction per process step. The domain change and the outbox row
 * commit together; the Kafka relay publishes only after that commit.
 */
@Service
public class WorkflowActions {

    private final LedgerService ledger;
    private final StockService stock;
    private final OutboxService outbox;

    public WorkflowActions(LedgerService ledger, StockService stock, OutboxService outbox) {
        this.ledger = ledger;
        this.stock = stock;
        this.outbox = outbox;
    }

    @Transactional
    public LedgerResult holdFunds(HoldFundsCommand command, long jobKey) {
        var result = ledger.holdFunds(command, jobKey);
        if (result instanceof LedgerResult.FundsHeld held) {
            outbox.append(held.orderReference(), "DistributorBalanceHeld", held);
        }
        return result;
    }

    @Transactional
    public LedgerResult captureFunds(String reservationId) {
        var result = ledger.captureFunds(reservationId);
        if (result instanceof LedgerResult.FundsCaptured captured) {
            outbox.append(captured.orderReference(), "FundsCaptured", captured);
        }
        return result;
    }

    @Transactional
    public LedgerResult releaseFunds(String reservationId, String reason) {
        var result = ledger.releaseFunds(reservationId, reason);
        if (result instanceof LedgerResult.FundsReleased released) {
            outbox.append(released.orderReference(), "FundsReleased", released);
        }
        return result;
    }

    @Transactional
    public String reserveStock(String orderReference, String depotCode, String sku, int quantity, long jobKey) {
        var batchNo = stock.reserveStock(orderReference, depotCode, sku, quantity, jobKey);
        outbox.append(orderReference, "StockReserved", Map.of(
                "orderReference", orderReference,
                "depotCode", depotCode,
                "sku", sku,
                "batchNo", batchNo,
                "quantity", quantity));
        return batchNo;
    }

    @Transactional
    public void releaseStock(String orderReference, String reason) {
        if (stock.releaseStock(orderReference, reason)) {
            outbox.append(orderReference, "StockReleased", Map.of(
                    "orderReference", orderReference,
                    "reason", reason));
        }
    }
}
