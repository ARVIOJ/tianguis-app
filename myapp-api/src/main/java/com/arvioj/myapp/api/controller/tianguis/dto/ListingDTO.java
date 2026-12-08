package com.arvioj.myapp.api.controller.tianguis.dto;

import com.arvioj.myapp.domain.entity.closet.ItemCategory;

/**
 * Una prenda sobre el mantel. `photoUrl` ya viene firmada; `likedByMe`
 * solo tiene sentido cuando se mira el puesto de alguien mas.
 */
public record ListingDTO(
        Integer id,
        Integer itemId,
        String name,
        String brand,
        ItemCategory category,
        String photoUrl,
        String note,
        boolean active,
        boolean traded,
        int interestCount,
        boolean likedByMe
) {}
