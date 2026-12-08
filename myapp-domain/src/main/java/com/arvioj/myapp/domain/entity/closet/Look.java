package com.arvioj.myapp.domain.entity.closet;

import com.arvioj.myapp.domain.entity.base.AuditableEntity;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Una combinacion de items -- puede mezclar ropa, maquillaje, brocha y
 * fragancia en un mismo look.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "closet_look")
public class Look extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "organization_id", nullable = false)
    private Integer organizationId;

    @Column(nullable = false)
    private String name;

    private String notes;

    /** Calificacion de 1 a 5 sobre que tan bien salio el look. */
    private Integer rating;

    /**
     * Dónde quedó pegado cada recorte sobre el tapete. Va en JSONB por la
     * misma razón que Item.attributes: es una estructura que solo le importa
     * al lienzo y que va a seguir cambiando sin tocar el esquema.
     *
     *   {"pieces": [{"itemId": 3, "x": 42.5, "y": 61.0, "rot": -4, "scale": 1.2, "z": 5}]}
     *
     * x/y son porcentajes del tapete, no pixeles: así el look se ve igual en
     * una laptop que en el telefono. Si el look nunca se abrio en el tablero
     * viene null y el cliente acomoda las piezas solo.
     */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private Map<String, Object> canvas;

    @ManyToMany
    @JoinTable(
            name = "closet_look_item",
            joinColumns = @JoinColumn(name = "look_id"),
            inverseJoinColumns = @JoinColumn(name = "item_id")
    )
    @Builder.Default
    private Set<Item> items = new HashSet<>();
}
