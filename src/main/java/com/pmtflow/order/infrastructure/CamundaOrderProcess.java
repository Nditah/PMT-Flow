package com.pmtflow.order.infrastructure;

import com.pmtflow.order.application.OrderProcess;
import com.pmtflow.order.domain.PlaceOrderRequest;
import io.camunda.client.CamundaClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;

@Component
@ConditionalOnProperty(name = "camunda.client.enabled", havingValue = "true", matchIfMissing = true)
public class CamundaOrderProcess implements OrderProcess {

    private static final Logger log = LoggerFactory.getLogger(CamundaOrderProcess.class);

    private final CamundaClient camunda;

    public CamundaOrderProcess(CamundaClient camunda) {
        this.camunda = camunda;
    }

    @Override
    public long startOrder(String orderReference, PlaceOrderRequest request) {
        var instance = camunda.newCreateInstanceCommand()
                .bpmnProcessId("order-to-authorize")
                .latestVersion()
                .variables(Map.of(
                        "orderReference", orderReference,
                        "distributorId", request.distributorId(),
                        "amount", request.amount(),
                        "currency", request.currency(),
                        "depotCode", request.depotCode(),
                        "sku", request.sku(),
                        "quantity", request.quantity()
                ))
                .send()
                .join();
        log.info("Started order-to-authorize for {} as process {}", orderReference, instance.getProcessInstanceKey());
        return instance.getProcessInstanceKey();
    }

    @Override
    public void confirmGateOut(String orderReference) {
        camunda.newPublishMessageCommand()
                .messageName("depot-gate-out")
                .correlationKey(orderReference)
                .variables(Map.of("gateOutAt", Instant.now().toString()))
                .timeToLive(Duration.ofMinutes(10))
                .send()
                .join();
        log.info("Published depot-gate-out for {}", orderReference);
    }
}
