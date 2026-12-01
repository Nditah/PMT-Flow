package com.pmtflow.order;

import com.pmtflow.order.application.IdempotencyMismatchException;
import com.pmtflow.order.application.OrderService;
import com.pmtflow.order.domain.PlaceOrderRequest;
import com.pmtflow.support.AppPostgresTest;
import com.pmtflow.support.ScriptedOrderProcess;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OrderServiceTest extends AppPostgresTest {

    @Autowired OrderService orders;
    @Autowired ScriptedOrderProcess processes;

    @BeforeEach
    void clearStartedProcesses() {
        processes.clear();
    }

    @Test
    void sameKeyReturnsTheOriginalOrderWithoutStartingAnotherProcess() {
        var request = request();

        var first = orders.place("key-1", request);
        var second = orders.place("key-1", request);

        assertThat(second).isEqualTo(first);
        assertThat(processes.started()).containsExactly(first.orderReference());
    }

    @Test
    void sameKeyWithADifferentBodyIsRejected() {
        orders.place("key-2", request());

        assertThatThrownBy(() -> orders.place("key-2", new PlaceOrderRequest(
                "dist-001", new BigDecimal("1.00"), "NGN", "APAPA", "SAE-15W40", 2)))
                .isInstanceOf(IdempotencyMismatchException.class);
        assertThat(processes.started()).hasSize(1);
    }

    @Test
    void concurrentCallsWithTheSameKeyStartOneProcess() throws Exception {
        var request = request();
        try (var pool = Executors.newFixedThreadPool(8)) {
            var tasks = new ArrayList<Future<String>>();
            for (var i = 0; i < 8; i++) {
                tasks.add(pool.submit(() -> orders.place("key-race", request).orderReference()));
            }
            var references = new ArrayList<String>();
            for (var task : tasks) {
                references.add(task.get());
            }
            assertThat(references).containsOnly(references.getFirst());
        }
        assertThat(processes.started()).hasSize(1);
    }

    private static PlaceOrderRequest request() {
        return new PlaceOrderRequest(
                "dist-001", new BigDecimal("1000.00"), "NGN", "APAPA", "SAE-15W40", 5);
    }
}
