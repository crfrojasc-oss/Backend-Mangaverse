package com.example.backEnd.dto;

import java.time.LocalDate;

public record AdminUserResponse(
        Long id,
        String username,
        String nombre,
        String apellido,
        String email,
        LocalDate fecha,
        String rol) {
}
