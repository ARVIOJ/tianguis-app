package com.arvioj.myapp.api.controller.tianguis.dto;

import com.arvioj.myapp.domain.entity.closet.ItemCategory;

import java.time.LocalDate;

/** Una prenda que lleva tiempo sin salir y podria irse al puesto. */
public record SuggestionDTO(
        Integer itemId,
        String name,
        String brand,
        ItemCategory category,
        String photoUrl,
        LocalDate lastWorn,
        Long daysIdle
) {}
