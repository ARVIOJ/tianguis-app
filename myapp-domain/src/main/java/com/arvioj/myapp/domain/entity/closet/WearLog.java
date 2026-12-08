package com.arvioj.myapp.domain.entity.closet;

import com.arvioj.myapp.domain.entity.base.AuditableEntity;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

/**
 * Registro de uso: cada vez que te pones un item suelto o un look completo.
 * Es la base para el costo-por-uso y las graficas de que tanto usas cada
 * cosa.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "closet_wear_log")
public class WearLog extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "item_id")
    private Integer itemId; // nulo si el registro es de un look completo

    @Column(name = "look_id")
    private Integer lookId; // nulo si el registro es de un item suelto

    @Column(name = "worn_at", nullable = false)
    private LocalDate wornAt;

    private String occasion;
}
