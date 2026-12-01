package com.pmtflow.workflow.workers;

import com.pmtflow.workflow.application.WorkflowActions;
import io.camunda.client.annotation.JobWorker;
import io.camunda.client.api.response.ActivatedJob;
import io.camunda.client.api.worker.JobClient;
import org.springframework.stereotype.Component;

@Component
public class ReleaseStockWorker {

    private final WorkflowActions actions;

    public ReleaseStockWorker(WorkflowActions actions) {
        this.actions = actions;
    }

    @JobWorker(type = "release-stock", autoComplete = false)
    public void handle(JobClient client, ActivatedJob job) {
        var orderReference = (String) job.getVariablesAsMap().get("orderReference");
        actions.releaseStock(orderReference, "COMPENSATION");
        client.newCompleteCommand(job.getKey()).send().join();
    }
}
