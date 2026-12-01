package com.pmtflow.order.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record GateOutRequest(
        @Schema(example = "ORD-7659a263") @NotBlank String orderReference
) {}
