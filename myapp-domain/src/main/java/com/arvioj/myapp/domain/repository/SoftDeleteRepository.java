package com.arvioj.myapp.domain.repository;

import com.arvioj.myapp.domain.entity.base.AuditableEntity;
import com.arvioj.myapp.domain.exception.ResourceNotFoundException;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.repository.NoRepositoryBean;
import org.springframework.lang.NonNull;

import java.io.Serializable;
import java.sql.Timestamp;
import java.time.Instant;

/**
 * Contrato base para repositorios con borrado logico: en vez de un DELETE
 * fisico, marca us_deleted / ts_deleted y guarda.
 *
 * El id del usuario que borra se recibe como parametro en vez de leerse del
 * SecurityContext aqui (ese detalle vive en la capa de servicio de myapp-api,
 * para no acoplar el modulo de dominio a Spring Security).
 */
@NoRepositoryBean
public interface SoftDeleteRepository<T extends AuditableEntity, ID extends Serializable> extends JpaRepository<T, ID> {

    default void softDelete(@NonNull T entity, Integer deletedByUserId) {
        entity.setUsDeleted(deletedByUserId);
        entity.setTsDeleted(Timestamp.from(Instant.now()));
        save(entity);
    }

    default void softDeleteById(@NonNull ID id, Integer deletedByUserId) {
        T entity = findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Entidad con id " + id + " no encontrada"));
        softDelete(entity, deletedByUserId);
    }
}
