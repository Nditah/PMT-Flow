package com.pmtflow.order.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.math.BigDecimal;

public record PlaceOrderRequest(
        @Schema(example = "dist-001") @NotBlank String distributorId,
        @Schema(example = "1000.00") @NotNull @DecimalMin(value = "0.0001") BigDecimal amount,
        @Schema(example = "NGN") @NotBlank @Pattern(regexp = "[A-Z]{3}") String currency,
        @Schema(example = "APAPA") @NotBlank String depotCode,
        @Schema(example = "SAE-15W40") @NotBlank String sku,
        @Schema(example = "5") @Min(1) int quantity
) {}
