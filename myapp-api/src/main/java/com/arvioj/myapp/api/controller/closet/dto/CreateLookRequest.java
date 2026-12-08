package com.arvioj.myapp.api.controller.closet.dto;

import jakarta.validation.constraints.NotBlank;

import java.util.List;

/**
 * itemIds es opcional: el flujo normal es crear el look vacio y despues ir
 * arrastrando recortes al tablero, que es lo que guarda PUT /looks/{id}/canvas.
 */
public record CreateLookRequest(@NotBlank String name, String notes, List<Integer> itemIds) {}
