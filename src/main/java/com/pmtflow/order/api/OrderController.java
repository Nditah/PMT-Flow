package com.pmtflow.order.api;

import com.pmtflow.order.application.OrderService;
import com.pmtflow.order.domain.OrderResponse;
import com.pmtflow.order.domain.PlaceOrderRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Validated
@Tag(name = "Orders")
public class OrderController {

    private final OrderService orders;

    public OrderController(OrderService orders) {
        this.orders = orders;
    }

    @PostMapping("/orders")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Place a prepaid order",
            description = "Accepts the order and starts order-to-authorize. "
                    + "The same Idempotency-Key and the same body return the original order. "
                    + "The same key with a different body returns 422. A missing key returns 400.")
    public OrderResponse placeOrder(
            @Parameter(example = "demo-happy-path")
            @RequestHeader("Idempotency-Key") @NotBlank String idempotencyKey,
            @Valid @RequestBody PlaceOrderRequest request) {
        return orders.place(idempotencyKey, request);
    }
}
