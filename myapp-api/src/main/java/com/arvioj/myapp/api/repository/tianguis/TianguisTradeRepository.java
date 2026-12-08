package com.arvioj.myapp.api.repository.tianguis;

import com.arvioj.myapp.domain.entity.tianguis.TianguisTrade;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TianguisTradeRepository extends JpaRepository<TianguisTrade, Integer> {

    Optional<TianguisTrade> findByListingAIdAndListingBId(Integer listingAId, Integer listingBId);

    List<TianguisTrade> findByStallAIdOrStallBId(Integer stallAId, Integer stallBId);
}
