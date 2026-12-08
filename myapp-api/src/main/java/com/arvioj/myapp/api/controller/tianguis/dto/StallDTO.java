package com.arvioj.myapp.api.controller.tianguis.dto;

/**
 * Mi propio puesto. `hasLocation` en vez de lat/lng a proposito: la app
 * solo necesita saber si ya se guardo una ubicacion, y no devolverla
 * quita la tentacion de pintarla en un mapa.
 */
public record StallDTO(
        Integer id,
        String name,
        String zone,
        String contact,
        boolean hasLocation,
        boolean open,
        Integer autoPublishDays,
        int publishedCount
) {}
