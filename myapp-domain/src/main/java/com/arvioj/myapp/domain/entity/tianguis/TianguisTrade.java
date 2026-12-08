package com.arvioj.myapp.domain.entity.tianguis;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.sql.Timestamp;
import java.time.LocalDateTime;

/**
 * El trueque concreto: esta prenda por esta otra.
 *
 * Los dos lados se guardan ordenados (stallA siempre es el id menor) para
 * que "tu prenda por la mia" y "mi prenda por la tuya" sean la misma fila
 * y no dos trueques distintos compitiendo. Quien confirma se resuelve
 * comparando su puesto contra stallA.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(
        name = "tianguis_trade",
        uniqueConstraints = @UniqueConstraint(columnNames = {"listing_a_id", "listing_b_id"})
)
public class TianguisTrade {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "stall_a_id", nullable = false)
    private Integer stallAId;

    @Column(name = "listing_a_id", nullable = false)
    private Integer listingAId;

    @Column(name = "stall_b_id", nullable = false)
    private Integer stallBId;

    @Column(name = "listing_b_id", nullable = false)
    private Integer listingBId;

    @Column(name = "confirmed_a", nullable = false)
    @Builder.Default
    private boolean confirmedA = false;

    @Column(name = "confirmed_b", nullable = false)
    @Builder.Default
    private boolean confirmedB = false;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private TradeStatus status = TradeStatus.PENDIENTE;

    @CreationTimestamp
    @Column(name = "ts_created")
    private Timestamp tsCreated;

    @Column(name = "ts_closed")
    private Timestamp tsClosed;

    /* ---------- la cita ----------
     * Vive aqui y no en una tabla aparte porque no tiene vida propia: sin
     * trueque cerrado no hay nada que acordar. Quien propone queda en
     * meetByStallId, y el otro es quien confirma; si el otro propone algo
     * distinto, se sobrescribe y meetConfirmed vuelve a false. */

    @Column(name = "meet_place")
    private String meetPlace;

    @Column(name = "meet_at")
    private LocalDateTime meetAt;

    @Column(name = "meet_note", length = 280)
    private String meetNote;

    @Column(name = "meet_by_stall_id")
    private Integer meetByStallId;

    @Column(name = "meet_confirmed", nullable = false)
    @Builder.Default
    private boolean meetConfirmed = false;
}
