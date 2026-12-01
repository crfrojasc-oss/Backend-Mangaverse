package com.example.backEnd.dto;

import java.time.LocalDate;

public record CouponResponse(
        Long id,
        String codigo,
        String descuento,
        LocalDate inicio,
        LocalDate vencimiento,
        String estado) {
}
