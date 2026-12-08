package com.arvioj.myapp.domain.entity.tianguis;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.sql.Timestamp;

/**
 * "Me late": un puesto levanto la mano por una prenda de otro puesto.
 *
 * El match no se guarda como fila propia -- se deduce cuando existen dos
 * intereses cruzados entre los mismos dos puestos. Asi no hay dos verdades
 * que puedan desincronizarse: quitar un "me late" deshace el match solo.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(
        name = "tianguis_interest",
        uniqueConstraints = @UniqueConstraint(columnNames = {"listing_id", "from_stall_id"})
)
public class TianguisInterest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "listing_id", nullable = false)
    private Integer listingId;

    /** El puesto al que le gusto la prenda. */
    @Column(name = "from_stall_id", nullable = false)
    private Integer fromStallId;

    @CreationTimestamp
    @Column(name = "ts_created")
    private Timestamp tsCreated;
}
