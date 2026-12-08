package com.arvioj.myapp.domain.entity.closet;

/**
 * Los adornos que se pueden pegar en el tapete de un look.
 *
 * Es un enum y no un String libre a proposito: lo que llega del cliente se
 * guarda tal cual en el JSONB del lienzo, y sin esta lista cerrada
 * cualquiera podria dejar ahi texto arbitrario. Jackson rechaza con 400 lo
 * que no este aqui.
 *
 * Tiene que ir en el mismo orden que STICKER_KINDS en
 * myapp-client/src/app/shared/sticker/sticker.component.ts.
 */
public enum StickerKind {
    TIJERAS,
    CARRETE,
    ALFILER,
    BOTON,
    CINTA,
    GANCHO,
    ETIQUETA,
    POLAROID,
    CHINCHETA,
    ESTRELLA,
    CORAZON,
    FLOR
}
