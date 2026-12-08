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

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

/**
 * Una prenda, producto de maquillaje, brocha o fragancia. En vez de una
 * tabla por categoria, "attributes" guarda en JSONB los campos que varian
 * segun el tipo. Una tabla por categoria obligaria a migrar el esquema cada
 * vez que aparezca un atributo nuevo; esto no.
 *
 * Ejemplos de "attributes" segun category:
 *  ROPA:        {"talla": "M", "color": "negro", "temporada": "otono"}
 *  MAQUILLAJE:  {"tono": "N4", "acabado": "mate", "mlRestante": 12.5}
 *  BROCHA:      {"tipoCerda": "sintetica", "uso": "base"}
 *  FRAGANCIA:   {"notas": ["citrico","amaderado"], "mlRestante": 30}
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "closet_item")
public class Item extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "organization_id", nullable = false)
    private Integer organizationId;

    @Column(nullable = false)
    private String name;

    private String brand;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ItemCategory category;

    @Column(name = "photo_key")
    private String photoKey;

    private BigDecimal price;

    @Column(name = "purchase_date")
    private LocalDate purchaseDate;

    @Column(nullable = false)
    @Builder.Default
    private boolean active = true;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private Map<String, Object> attributes;
}
