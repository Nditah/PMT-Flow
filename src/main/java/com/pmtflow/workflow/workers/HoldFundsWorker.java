package com.pmtflow.workflow.workers;

import com.pmtflow.ledger.domain.HoldFundsCommand;
import com.pmtflow.ledger.domain.LedgerResult;
import com.pmtflow.workflow.application.WorkflowActions;
import io.camunda.client.annotation.JobWorker;
import io.camunda.client.api.response.ActivatedJob;
import io.camunda.client.api.worker.JobClient;
import io.micrometer.observation.annotation.Observed;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Map;

@Component
public class HoldFundsWorker {

    private final WorkflowActions actions;

    public HoldFundsWorker(WorkflowActions actions) {
        this.actions = actions;
    }

    @Observed(name = "worker.holdFunds")
    @JobWorker(type = "hold-prepaid-balance", autoComplete = false)
    public void handle(JobClient client, ActivatedJob job) {
        var vars = job.getVariablesAsMap();
        var command = new HoldFundsCommand(
                (String) vars.get("orderReference"),
                (String) vars.get("distributorId"),
                new BigDecimal(vars.get("amount").toString()),
                (String) vars.get("currency")
        );

        switch (actions.holdFunds(command, job.getKey())) {
            case LedgerResult.FundsHeld held -> client.newCompleteCommand(job.getKey())
                    .variables(Map.of(
                            "reservationId", held.reservationId(),
                            "holdExpiresAt", held.expiresAt().toString()
                    ))
                    .send()
                    .join();
            case LedgerResult.InsufficientFunds insufficient -> client.newThrowErrorCommand(job.getKey())
                    .errorCode("INSUFFICIENT_FUNDS")
                    .errorMessage("Available: " + insufficient.available())
                    .send()
                    .join();
            default -> throw new IllegalStateException("Unexpected hold result");
        }
    }
}
