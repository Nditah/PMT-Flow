package com.pmtflow.workflow.workers;

import io.camunda.client.annotation.JobWorker;
import io.camunda.client.api.response.ActivatedJob;
import io.camunda.client.api.worker.JobClient;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;

@Component
public class AssignHaulageWorker {

    private static final Logger log = LoggerFactory.getLogger(AssignHaulageWorker.class);

    private final Retry haulage = Retry.of("haulage", RetryConfig.custom()
            .maxAttempts(3)
            .waitDuration(Duration.ofMillis(50))
            .build());

    @JobWorker(type = "assign-haulage-waybill", autoComplete = false)
    public void handle(JobClient client, ActivatedJob job) {
        var assignment = haulage.executeSupplier(this::assign);
        log.info("Assigned {} / {} for job {}", assignment.truckId(), assignment.waybillNo(), job.getKey());
        client.newCompleteCommand(job.getKey())
                .variables(Map.of("truckId", assignment.truckId(), "waybillNo", assignment.waybillNo()))
                .send()
                .join();
    }

    private Assignment assign() {
        return new Assignment(
                "TRUCK-" + UUID.randomUUID().toString().substring(0, 6),
                "WAY-" + UUID.randomUUID().toString().substring(0, 8));
    }

    private record Assignment(String truckId, String waybillNo) {}
}
