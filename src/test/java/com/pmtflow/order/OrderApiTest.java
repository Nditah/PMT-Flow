package com.pmtflow.order;

import com.pmtflow.order.api.GateOutController;
import com.pmtflow.order.api.OrderController;
import com.pmtflow.order.application.OrderProcess;
import com.pmtflow.order.application.OrderService;
import com.pmtflow.order.domain.OrderResponse;
import com.pmtflow.shared.api.ApiExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {OrderController.class, GateOutController.class})
@Import(ApiExceptionHandler.class)
class OrderApiTest {

    @Autowired MockMvc mvc;
    @MockitoBean OrderService orders;
    @MockitoBean OrderProcess processes;

    @Test
    void rejectsAnInvalidOrder() throws Exception {
        mvc.perform(post("/api/v1/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Idempotency-Key", "k1")
                        .content("""
                                {"distributorId":"","amount":-1,"currency":"ngn","depotCode":"","sku":"","quantity":0}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void requiresAnIdempotencyKey() throws Exception {
        mvc.perform(post("/api/v1/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void acceptsAValidOrder() throws Exception {
        when(orders.place(eq("k1"), any())).thenReturn(new OrderResponse(7L, "ORD-1"));

        mvc.perform(post("/api/v1/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Idempotency-Key", "k1")
                        .content(validBody()))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.orderReference").value("ORD-1"))
                .andExpect(jsonPath("$.processInstanceKey").value(7));
    }

    @Test
    void gateOutPublishesTheMessage() throws Exception {
        mvc.perform(post("/api/v1/gate-out")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orderReference\":\"ORD-1\"}"))
                .andExpect(status().isNoContent());

        verify(processes).confirmGateOut("ORD-1");
    }

    private static String validBody() {
        return """
                {"distributorId":"dist-001","amount":1000.00,"currency":"NGN","depotCode":"APAPA","sku":"SAE-15W40","quantity":5}
                """;
    }
}
