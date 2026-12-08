package com.arvioj.myapp.api.repository.closet;

import com.arvioj.myapp.domain.entity.closet.Look;
import com.arvioj.myapp.domain.repository.SoftDeleteRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface LookRepository extends SoftDeleteRepository<Look, Integer> {

    /**
     * JOIN FETCH trae los items en la misma consulta -- evita el problema
     * de lazy loading sin tener que forzar EAGER en la entidad para
     * cualquier otra consulta de Look que no necesite los items.
     */
    @Query("""
        SELECT DISTINCT l FROM Look l
        LEFT JOIN FETCH l.items
        WHERE l.tsDeleted IS NULL AND l.organizationId = :organizationId
        ORDER BY l.name
    """)
    List<Look> findAllActiveWithItems(Integer organizationId);
}
