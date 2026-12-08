package com.arvioj.myapp.api.controller.tianguis.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

/**
 * Donde y cuando se ven. La hora va como LocalDateTime a proposito: las dos
 * personas estan en la misma ciudad, y meter zonas horarias aqui solo
 * abriria la puerta a que uno lea una hora distinta a la que el otro
 * escribio.
 */
public record ProposeMeetupRequest(
        @NotBlank @Size(max = 255) String place,
        @NotNull LocalDateTime at,
        @Size(max = 280) String note
) {}
