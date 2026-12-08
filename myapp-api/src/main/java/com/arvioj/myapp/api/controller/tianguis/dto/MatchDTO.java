package com.arvioj.myapp.api.controller.tianguis.dto;

import java.util.List;

/**
 * Un match es con una persona, no con una prenda: a mi me late algo de su
 * puesto y a esa persona le late algo del mio. De ahi salen los trueques
 * posibles, que es lo que se confirma despues.
 */
public record MatchDTO(
        Integer stallId,
        String stallName,
        String zone,
        Double distanceKm,
        /** Prendas suyas que a mi me laten. */
        List<ListingDTO> theirs,
        /** Prendas mias que a esa persona le laten. */
        List<ListingDTO> mine,
        /** Trueques ya propuestos entre los dos puestos. */
        List<TradeDTO> trades
) {}
