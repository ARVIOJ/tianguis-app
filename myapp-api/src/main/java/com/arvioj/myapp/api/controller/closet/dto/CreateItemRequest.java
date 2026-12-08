package com.arvioj.myapp.api.controller.closet.dto;

import com.arvioj.myapp.domain.entity.closet.ItemCategory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

public record CreateItemRequest(
        @NotBlank String name,
        String brand,
        @NotNull ItemCategory category,
        String photoKey,
        BigDecimal price,
        LocalDate purchaseDate,
        Map<String, Object> attributes
) {}
