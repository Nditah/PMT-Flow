package com.pmtflow.support;

import com.pmtflow.order.application.OrderProcess;
import com.pmtflow.order.domain.PlaceOrderRequest;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

public class ScriptedOrderProcess implements OrderProcess {

    private final AtomicLong keys = new AtomicLong(100);
    private final List<String> started = new CopyOnWriteArrayList<>();

    @Override
    public long startOrder(String orderReference, PlaceOrderRequest request) {
        started.add(orderReference);
        return keys.incrementAndGet();
    }

    @Override
    public void confirmGateOut(String orderReference) {
        // HTTP tests assert the call through a mock. This stub records nothing.
    }

    public List<String> started() {
        return List.copyOf(started);
    }

    public void clear() {
        started.clear();
    }
}
