package com.arvioj.myapp.domain.entity.base;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.sql.Timestamp;

/**
 * Base con auditoria y borrado logico. Toda entidad "de negocio" extiende de
 * esta clase para heredar los campos de creacion, actualizacion y borrado,
 * y no repetirlos en cada tabla.
 */
@Getter
@Setter
@MappedSuperclass
public abstract class AuditableEntity implements Serializable {

    @Column(name = "us_created")
    private Integer usCreated;

    @Column(name = "ts_created")
    private Timestamp tsCreated;

    @Column(name = "us_updated")
    private Integer usUpdated;

    @Column(name = "ts_updated")
    private Timestamp tsUpdated;

    @Column(name = "us_deleted")
    private Integer usDeleted;

    @Column(name = "ts_deleted")
    private Timestamp tsDeleted;

    public boolean isDeleted() {
        return tsDeleted != null;
    }
}
