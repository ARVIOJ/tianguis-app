package com.arvioj.myapp.domain.entity.tianguis;

import com.arvioj.myapp.domain.entity.base.AuditableEntity;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Una prenda del closet puesta sobre el mantel del puesto.
 *
 * Publicar es un acto aparte de tener la prenda: el item sigue viviendo en
 * el closet y esta fila solo dice "esta esta a la vista y se puede
 * cambiar". Bajarla del puesto (active = false) no borra nada.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(
        name = "tianguis_listing",
        uniqueConstraints = @UniqueConstraint(columnNames = {"stall_id", "item_id"})
)
public class TianguisListing extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "stall_id", nullable = false)
    private Integer stallId;

    @Column(name = "item_id", nullable = false)
    private Integer itemId;

    /** "Casi no la usé", "me queda grande" -- lo que uno gritaria en el puesto. */
    @Column(length = 280)
    private String note;

    @Column(nullable = false)
    @Builder.Default
    private boolean active = true;

    /** Se marca cuando la prenda se fue en un trueque cerrado. */
    @Column(name = "traded", nullable = false)
    @Builder.Default
    private boolean traded = false;
}
