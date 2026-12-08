package com.arvioj.myapp.api.repository.closet;

import com.arvioj.myapp.domain.entity.closet.Item;
import com.arvioj.myapp.domain.entity.closet.ItemCategory;
import com.arvioj.myapp.domain.repository.SoftDeleteRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface ItemRepository extends SoftDeleteRepository<Item, Integer> {

    List<Item> findByTsDeletedIsNullAndOrganizationIdAndCategoryOrderByNameAsc(Integer organizationId, ItemCategory category);

    List<Item> findByTsDeletedIsNullAndOrganizationIdOrderByNameAsc(Integer organizationId);

    /**
     * Los items de esta lista que de verdad son de este closet y siguen
     * vivos. Se usa al armar un look: filtra en la consulta en vez de
     * confiar en los ids que mando el cliente.
     */
    List<Item> findByTsDeletedIsNullAndOrganizationIdAndIdIn(Integer organizationId, Collection<Integer> ids);
}
