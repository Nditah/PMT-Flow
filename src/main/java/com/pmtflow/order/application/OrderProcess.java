package com.pmtflow.order.application;

import com.pmtflow.order.domain.PlaceOrderRequest;

/**
 * Port the HTTP edge uses to talk to the process engine.
 * The Camunda adapter is the only class that knows the client API.
 */
public interface OrderProcess {

    long startOrder(String orderReference, PlaceOrderRequest request);

    void confirmGateOut(String orderReference);
}
