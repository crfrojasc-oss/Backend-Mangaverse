package com.example.backEnd.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

@JsonIgnoreProperties(ignoreUnknown = true)
public record CouponRequest(
        @NotBlank @Size(max = 64) String codigo,
        @NotBlank @Size(max = 64) String descuento,
        @NotNull LocalDate inicio,
        @NotNull LocalDate vencimiento,
        @NotBlank String estado) {
}
