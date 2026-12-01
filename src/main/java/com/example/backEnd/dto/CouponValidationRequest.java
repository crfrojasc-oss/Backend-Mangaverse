package com.example.backEnd.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

@JsonIgnoreProperties(ignoreUnknown = true)
public record CouponValidationRequest(
        @NotBlank @Size(max = 64) String codigo,
        @NotNull @DecimalMin("0.0") BigDecimal subtotal) {
}
