package com.arvioj.myapp.api.controller.closet.dto;

import com.arvioj.myapp.domain.entity.closet.ItemCategory;

/**
 * Version resumida de un Item para cuando aparece dentro de un Look --
 * no se manda el Item completo (atributos JSONB, auditoria, precio), solo
 * lo que el tablero necesita para dibujar el recorte: como se llama, de
 * que categoria es y donde esta la foto.
 *
 * photoUrl ya viene como URL firmada de lectura, igual que en la lista de
 * items: el cliente nunca ve la key de S3.
 */
public record ItemSummaryDTO(Integer id, String name, ItemCategory category, String photoUrl) {
}
