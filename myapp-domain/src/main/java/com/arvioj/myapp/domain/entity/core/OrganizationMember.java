package com.arvioj.myapp.domain.entity.core;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.sql.Timestamp;

/**
 * Quien tiene acceso a un closet y con que rol. Guarda el correo
 * directamente en vez de una FK a iam_user, asi que
 * invitar a alguien funciona aunque esa persona nunca haya entrado a la
 * app todavia (se resuelve por correo la primera vez que inicia sesion).
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(
        name = "core_organization_member",
        uniqueConstraints = @UniqueConstraint(columnNames = {"organization_id", "email"})
)
public class OrganizationMember {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "organization_id", nullable = false)
    private Integer organizationId;

    @Column(nullable = false)
    private String email;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OrgRole role;

    @CreationTimestamp
    @Column(name = "ts_created")
    private Timestamp tsCreated;
}
