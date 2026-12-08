package com.arvioj.myapp.api.repository.tianguis;

import com.arvioj.myapp.domain.entity.tianguis.TianguisListing;
import com.arvioj.myapp.domain.repository.SoftDeleteRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface TianguisListingRepository extends SoftDeleteRepository<TianguisListing, Integer> {

    List<TianguisListing> findByTsDeletedIsNullAndStallIdOrderByIdDesc(Integer stallId);

    List<TianguisListing> findByTsDeletedIsNullAndStallIdAndActiveIsTrueAndTradedIsFalse(Integer stallId);

    List<TianguisListing> findByTsDeletedIsNullAndStallIdInAndActiveIsTrueAndTradedIsFalse(Collection<Integer> stallIds);

    Optional<TianguisListing> findByTsDeletedIsNullAndStallIdAndItemId(Integer stallId, Integer itemId);
}
