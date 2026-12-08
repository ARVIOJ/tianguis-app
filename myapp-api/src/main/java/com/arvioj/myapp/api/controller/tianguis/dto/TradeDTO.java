package com.arvioj.myapp.api.controller.tianguis.dto;

import com.arvioj.myapp.domain.entity.tianguis.TradeStatus;

import java.time.LocalDateTime;

/**
 * Un trueque concreto visto desde MI puesto: que doy, que recibo, si falta
 * mi palabra o la de la otra persona, y como quedaron de verse.
 *
 * `theirContact` solo viene lleno cuando el trueque esta HECHO. Antes de
 * eso, el contacto de la otra persona no es asunto de nadie.
 */
public record TradeDTO(
        Integer id,
        Integer myListingId,
        Integer theirListingId,
        String myItemName,
        String theirItemName,
        boolean confirmedByMe,
        boolean confirmedByThem,
        TradeStatus status,

        /* ---------- la cita ---------- */
        String meetPlace,
        LocalDateTime meetAt,
        String meetNote,
        /** true si la ultima propuesta la hice yo: entonces falta que confirmen. */
        boolean meetProposedByMe,
        boolean meetConfirmed,
        /** Como contactar a la otra persona. Null mientras el trueque no cierre. */
        String theirContact
) {}
