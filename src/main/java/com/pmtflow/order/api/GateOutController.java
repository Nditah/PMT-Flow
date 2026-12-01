package com.pmtflow.order.api;

import com.pmtflow.order.application.OrderProcess;
import com.pmtflow.order.domain.GateOutRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Gate-out")
public class GateOutController {

    private final OrderProcess processes;

    public GateOutController(OrderProcess processes) {
        this.processes = processes;
    }

    @PostMapping("/gate-out")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Confirm depot gate-out",
            description = "Correlates the depot-gate-out message and lets the saga capture the hold. Returns 204.")
    public void confirmGateOut(@Valid @RequestBody GateOutRequest request) {
        processes.confirmGateOut(request.orderReference());
    }
}
