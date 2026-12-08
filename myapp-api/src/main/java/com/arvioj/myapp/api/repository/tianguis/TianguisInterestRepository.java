package com.arvioj.myapp.api.repository.tianguis;

import com.arvioj.myapp.domain.entity.tianguis.TianguisInterest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface TianguisInterestRepository extends JpaRepository<TianguisInterest, Integer> {

    /** Todo lo que este puesto ha marcado como "me late". */
    List<TianguisInterest> findByFromStallId(Integer fromStallId);

    Optional<TianguisInterest> findByListingIdAndFromStallId(Integer listingId, Integer fromStallId);

    /**
     * Los "me late" que recibieron las prendas de este puesto. El join va a
     * mano porque TianguisInterest guarda el id de la publicacion y no la
     * entidad: la relacion se recorre poco y no vale un @ManyToOne que
     * arrastre lazy loading a cada consulta.
     */
    @Query("""
        SELECT i FROM TianguisInterest i
        WHERE i.listingId IN (
            SELECT l.id FROM TianguisListing l
            WHERE l.stallId = :stallId AND l.tsDeleted IS NULL
        )
        ORDER BY i.tsCreated DESC
    """)
    List<TianguisInterest> findReceivedByStall(Integer stallId);

    /** Cuantos "me late" tiene cada publicacion, en una sola consulta. */
    @Query("""
        SELECT i.listingId, COUNT(i) FROM TianguisInterest i
        WHERE i.listingId IN :listingIds
        GROUP BY i.listingId
    """)
    List<Object[]> countByListingIds(Collection<Integer> listingIds);

    void deleteByListingIdAndFromStallId(Integer listingId, Integer fromStallId);
}
