package com.arvioj.myapp.api.controller.closet.dto;

import com.arvioj.myapp.domain.entity.closet.StickerKind;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * Lo que manda el tablero cada vez que se guarda un look.
 *
 * El lienzo es la unica fuente de verdad: los items del look se
 * re-sincronizan a partir de las piezas que quedaron pegadas, asi que
 * arrastrar un recorte al tapete lo agrega al look y quitarlo lo saca.
 * No hace falta un endpoint aparte para la lista de items.
 */
public record SaveCanvasRequest(@Valid List<Piece> pieces) {

    /** Una prenda recortada, o un adorno del tapete. */
    public enum PieceKind {ITEM, STICKER}

    /**
     * x/y son porcentajes del tapete (0-100) medidos al centro de la pieza;
     * scale multiplica el ancho base. Se validan aqui para que un cliente
     * roto no deje piezas fuera del lienzo o de un tamano absurdo.
     *
     * `kind` puede venir null: los lienzos guardados antes de que existieran
     * los stickers solo traen itemId, y se leen como ITEM. La coherencia
     * entre kind, itemId y sticker se revisa en LookService, no aqui,
     * porque depende de que el item sea de este closet.
     */
    public record Piece(
            PieceKind kind,
            Integer itemId,
            StickerKind sticker,
            @NotNull @DecimalMin("-20.0") @DecimalMax("120.0") Double x,
            @NotNull @DecimalMin("-20.0") @DecimalMax("120.0") Double y,
            @NotNull @DecimalMin("-180.0") @DecimalMax("180.0") Double rot,
            @NotNull @DecimalMin("0.2") @DecimalMax("4.0") Double scale,
            @NotNull Integer z
    ) {

        /** Sin `kind` explicito es una prenda: asi eran todos los lienzos viejos. */
        public PieceKind kindOrDefault() {
            return kind != null ? kind : PieceKind.ITEM;
        }
    }
}
