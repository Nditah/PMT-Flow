package com.pmtflow.workflow.workers;

import com.pmtflow.stock.application.StockService;
import com.pmtflow.workflow.application.WorkflowActions;
import io.camunda.client.annotation.JobWorker;
import io.camunda.client.api.response.ActivatedJob;
import io.camunda.client.api.worker.JobClient;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class ReserveStockWorker {

    private final WorkflowActions actions;

    public ReserveStockWorker(WorkflowActions actions) {
        this.actions = actions;
    }

    @JobWorker(type = "reserve-stock", autoComplete = false)
    public void handle(JobClient client, ActivatedJob job) {
        var vars = job.getVariablesAsMap();
        var orderReference = (String) vars.get("orderReference");
        var depotCode = (String) vars.get("depotCode");
        var sku = (String) vars.get("sku");
        int quantity = ((Number) vars.get("quantity")).intValue();

        try {
            var batchNo = actions.reserveStock(orderReference, depotCode, sku, quantity, job.getKey());
            client.newCompleteCommand(job.getKey())
                    .variables(Map.of("stockBatchNo", batchNo))
                    .send()
                    .join();
        } catch (StockService.StockUnavailableException ex) {
            client.newThrowErrorCommand(job.getKey())
                    .errorCode("STOCK_UNAVAILABLE")
                    .errorMessage(ex.getMessage())
                    .send()
                    .join();
        }
    }
}
