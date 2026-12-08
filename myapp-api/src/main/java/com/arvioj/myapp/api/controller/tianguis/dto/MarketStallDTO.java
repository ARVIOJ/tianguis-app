package com.arvioj.myapp.api.controller.tianguis.dto;

import java.util.List;

/**
 * Un puesto visto desde el pasillo del tianguis.
 *
 * `distanceKm` viene redondeado a un decimal y solo aparece cuando los dos
 * puestos guardaron ubicacion. Nunca se mandan coordenadas.
 */
public record MarketStallDTO(
        Integer id,
        String name,
        String zone,
        Double distanceKm,
        List<ListingDTO> listings
) {}
