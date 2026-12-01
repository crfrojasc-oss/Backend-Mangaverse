package com.example.backEnd.dto;

import java.math.BigDecimal;

public record CouponValidationResponse(
        String codigo,
        String tipo,
        BigDecimal valor,
        BigDecimal descuento) {
}
