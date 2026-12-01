package com.pmtflow.order.domain;

public record OrderResponse(
        long processInstanceKey,
        String orderReference
) {}
