package com.arvioj.myapp.api.controller.closet.dto;

import java.util.List;
import java.util.Map;

/**
 * DTO de respuesta para Look -- nunca se regresa la entidad de JPA
 * directo por HTTP. Se arma dentro de la transaccion (en
 * LookService), asi que nunca topa con una coleccion lazy sin inicializar.
 *
 * `canvas` es el JSONB tal cual: {"pieces": [...]} con la posicion de cada
 * recorte sobre el tapete. Viene null mientras el look no se haya abierto
 * en el tablero.
 */
public record LookResponseDTO(
        Integer id,
        String name,
        String notes,
        Integer rating,
        List<ItemSummaryDTO> items,
        Map<String, Object> canvas
) {
}
