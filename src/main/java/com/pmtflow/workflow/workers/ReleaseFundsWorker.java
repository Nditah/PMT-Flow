package com.pmtflow.workflow.workers;

import com.pmtflow.workflow.application.WorkflowActions;
import io.camunda.client.annotation.JobWorker;
import io.camunda.client.api.response.ActivatedJob;
import io.camunda.client.api.worker.JobClient;
import org.springframework.stereotype.Component;

@Component
public class ReleaseFundsWorker {

    private final WorkflowActions actions;

    public ReleaseFundsWorker(WorkflowActions actions) {
        this.actions = actions;
    }

    @JobWorker(type = "release-funds", autoComplete = false)
    public void handle(JobClient client, ActivatedJob job) {
        var vars = job.getVariablesAsMap();
        var reservationId = (String) vars.get("reservationId");
        var reason = (String) vars.getOrDefault("compensationReason", "SAGA_COMPENSATION");
        actions.releaseFunds(reservationId, reason);
        client.newCompleteCommand(job.getKey()).send().join();
    }
}
