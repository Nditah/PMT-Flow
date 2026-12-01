package com.pmtflow.workflow.workers;

import com.pmtflow.ledger.domain.LedgerResult;
import com.pmtflow.workflow.application.WorkflowActions;
import io.camunda.client.annotation.JobWorker;
import io.camunda.client.api.response.ActivatedJob;
import io.camunda.client.api.worker.JobClient;
import io.micrometer.observation.annotation.Observed;
import org.springframework.stereotype.Component;

@Component
public class CaptureFundsWorker {

    private final WorkflowActions actions;

    public CaptureFundsWorker(WorkflowActions actions) {
        this.actions = actions;
    }

    @Observed(name = "worker.captureFunds")
    @JobWorker(type = "capture-funds", autoComplete = false)
    public void handle(JobClient client, ActivatedJob job) {
        var reservationId = (String) job.getVariablesAsMap().get("reservationId");
        var result = actions.captureFunds(reservationId);
        if (!(result instanceof LedgerResult.FundsCaptured)) {
            throw new IllegalStateException("Unexpected capture result: " + result);
        }
        client.newCompleteCommand(job.getKey()).send().join();
    }
}
