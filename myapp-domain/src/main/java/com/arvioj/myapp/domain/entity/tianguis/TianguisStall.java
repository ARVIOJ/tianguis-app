package com.arvioj.myapp.domain.entity.tianguis;

import com.arvioj.myapp.domain.entity.base.AuditableEntity;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * El puesto de un closet en el tianguis: como se llama, en que rumbo pone
 * y si esta abierto. Uno por closet.
 *
 * Sobre la ubicacion: se guarda redondeada a dos decimales (~1 km) y NUNCA
 * sale por la API. Lo unico que ve el resto del tianguis es `zone` -- el
 * rumbo que la persona escribio a mano -- y una distancia aproximada. Con
 * coordenadas exactas, publicar tu ropa seria publicar tu domicilio.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "tianguis_stall", uniqueConstraints = @UniqueConstraint(columnNames = "organization_id"))
public class TianguisStall extends AuditableEntity {

    /** Precision a la que se recorta la ubicacion antes de guardarla. */
    public static final int LOCATION_DECIMALS = 2;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "organization_id", nullable = false)
    private Integer organizationId;

    /** Como se anuncia el puesto. Por omision, el nombre del closet. */
    @Column(nullable = false)
    private String name;

    /** El rumbo, escrito a mano: "Coyoacan", "cerca del metro Zapata". */
    private String zone;

    @Column(name = "lat")
    private Double lat;

    @Column(name = "lng")
    private Double lng;

    /** Un puesto cerrado no aparece en el tianguis ni recibe interes. */
    @Column(nullable = false)
    @Builder.Default
    private boolean open = false;

    /**
     * Si no es null, las prendas que lleven estos dias sin usarse se
     * publican solas. Null = solo se publica lo que la persona elige,
     * que es como arranca todo puesto.
     */
    @Column(name = "auto_publish_days")
    private Integer autoPublishDays;

    /**
     * Como localizarte cuando ya cerraron un cambio: WhatsApp, Instagram,
     * correo -- texto libre. Solo se le revela a quien tiene un trueque
     * HECHO contigo; en el pasillo no viaja nunca.
     */
    private String contact;

    public boolean hasLocation() {
        return lat != null && lng != null;
    }
}
