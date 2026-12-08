package com.arvioj.myapp.domain.entity.core;

import com.arvioj.myapp.domain.entity.base.AuditableEntity;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Un closet como espacio compartido. Cada usuario nuevo recibe uno
 * automaticamente al registrarse ("Mi closet"), y puede invitar a otras
 * personas al suyo o pertenecer a varios.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "core_organization")
public class Organization extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false)
    private String name;
}
