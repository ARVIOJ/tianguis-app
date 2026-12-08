package com.arvioj.myapp.api.repository.tianguis;

import com.arvioj.myapp.domain.entity.tianguis.TianguisStall;
import com.arvioj.myapp.domain.repository.SoftDeleteRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface TianguisStallRepository extends SoftDeleteRepository<TianguisStall, Integer> {

    Optional<TianguisStall> findByTsDeletedIsNullAndOrganizationId(Integer organizationId);

    /** Los puestos abiertos de los demas -- el tianguis propiamente dicho. */
    List<TianguisStall> findByTsDeletedIsNullAndOpenIsTrueAndIdNot(Integer excludedStallId);

    List<TianguisStall> findByIdIn(Collection<Integer> ids);
}
