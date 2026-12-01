package com.example.backEnd.dto;

import java.time.LocalDate;

public record AccountProfileResponse(
        String username,
        String nombre,
        String apellido,
        String email,
        LocalDate fecha,
        String rol) {
}
