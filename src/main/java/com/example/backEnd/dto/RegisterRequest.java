package com.example.backEnd.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

@JsonIgnoreProperties(ignoreUnknown = true)
public record RegisterRequest(
        @NotBlank @Size(max = 255) String username,
        @NotBlank @Size(min = 8, max = 72) String password,
        @Size(max = 255) String email,
        @Size(max = 255) String nombre,
        @Size(max = 255) String apellido,
        LocalDate fecha) {
}
