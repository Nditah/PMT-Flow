package com.pmtflow.e2e;

import com.pmtflow.ledger.persistence.DistributorBalanceRepository;
import com.pmtflow.support.PostgresIntegrationTest;
import io.camunda.client.CamundaClient;
import io.camunda.process.test.api.CamundaAssert;
import io.camunda.process.test.api.CamundaProcessTestContext;
import io.camunda.process.test.api.CamundaSpringProcessTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = "pmt.outbox.relay.enabled=false")
@CamundaSpringProcessTest
class OrderToAuthorizeProcessTest extends PostgresIntegrationTest {

    @Autowired CamundaClient camunda;
    @Autowired CamundaProcessTestContext context;
    @Autowired DistributorBalanceRepository balances;

    @Test
    void happyPath_holdsReservesAndCapturesAfterGateOut() {
        var instance = start("ORD-HAPPY", new BigDecimal("1000"), 5);

        CamundaAssert.assertThat(instance)
                .hasActiveElements("Gateway_WaitGateOut")
                .isWaitingForMessage("depot-gate-out", "ORD-HAPPY");

        camunda.newPublishMessageCommand()
                .messageName("depot-gate-out")
                .correlationKey("ORD-HAPPY")
                .timeToLive(Duration.ofMinutes(1))
                .send()
                .join();

        CamundaAssert.assertThat(instance)
                .isCompleted()
                .hasCompletedElements("End_Dispatched");

        var balance = balances.findByDistributorIdAndCurrency("dist-001", "NGN").orElseThrow();
        assertThat(balance.getAvailable()).isEqualByComparingTo("99000");
        assertThat(balance.getHeld()).isEqualByComparingTo("0");
    }

    @Test
    void insufficientFunds_endsOnTheRejectionPath() {
        var instance = start("ORD-POOR", new BigDecimal("200000"), 1);

        CamundaAssert.assertThat(instance)
                .isCompleted()
                .hasCompletedElements("End_Rejected_InsufficientFunds");

        var balance = balances.findByDistributorIdAndCurrency("dist-001", "NGN").orElseThrow();
        assertThat(balance.getAvailable()).isEqualByComparingTo("100000");
        assertThat(balance.getHeld()).isEqualByComparingTo("0");
    }

    @Test
    void stockUnavailable_compensatesTheHold() {
        var instance = start("ORD-STOCK", new BigDecimal("1000"), 5000);

        CamundaAssert.assertThat(instance)
                .isCompleted()
                .hasCompletedElements("End_Rejected_OutOfStock");

        var balance = balances.findByDistributorIdAndCurrency("dist-001", "NGN").orElseThrow();
        assertThat(balance.getAvailable()).isEqualByComparingTo("100000");
        assertThat(balance.getHeld()).isEqualByComparingTo("0");
    }

    @Test
    void gateOutTimeout_releasesFundsAndStock() {
        var instance = start("ORD-TIMEOUT", new BigDecimal("2500"), 4);
        CamundaAssert.assertThat(instance)
                .hasActiveElements("Gateway_WaitGateOut")
                .isWaitingForMessage("depot-gate-out", "ORD-TIMEOUT");

        context.increaseTime(Duration.ofHours(3));

        CamundaAssert.assertThat(instance)
                .isCompleted()
                .hasCompletedElements("End_TimedOut");

        var balance = balances.findByDistributorIdAndCurrency("dist-001", "NGN").orElseThrow();
        assertThat(balance.getAvailable()).isEqualByComparingTo("100000");
        assertThat(balance.getHeld()).isEqualByComparingTo("0");
        assertThat(jdbc.queryForObject(
                "SELECT quantity FROM stock_batch WHERE sku = 'SAE-15W40'", Integer.class))
                .isEqualTo(1000);
    }

    private io.camunda.client.api.response.ProcessInstanceEvent start(String orderReference, BigDecimal amount, int quantity) {
        return camunda.newCreateInstanceCommand()
                .bpmnProcessId("order-to-authorize")
                .latestVersion()
                .variables(Map.of(
                        "orderReference", orderReference,
                        "distributorId", "dist-001",
                        "amount", amount,
                        "currency", "NGN",
                        "depotCode", "APAPA",
                        "sku", "SAE-15W40",
                        "quantity", quantity
                ))
                .send()
                .join();
    }
}
