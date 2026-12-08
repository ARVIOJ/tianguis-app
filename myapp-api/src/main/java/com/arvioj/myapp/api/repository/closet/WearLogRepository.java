package com.arvioj.myapp.api.repository.closet;

import com.arvioj.myapp.domain.entity.closet.WearLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface WearLogRepository extends JpaRepository<WearLog, Integer> {

    List<WearLog> findByItemId(Integer itemId);

    /** Fechas en que un item se uso, ya sea directo o como parte de un look. */
    @Query(value = """
        SELECT worn_at FROM (
            SELECT worn_at FROM closet_wear_log WHERE item_id = :itemId
            UNION ALL
            SELECT wl.worn_at FROM closet_wear_log wl
            JOIN closet_look_item cli ON cli.look_id = wl.look_id
            WHERE cli.item_id = :itemId
        ) t
    """, nativeQuery = true)
    List<java.sql.Date> findWornDatesForItem(Integer itemId);

    /**
     * Cuenta usos por item, combinando usos directos (item_id en el
     * registro) con usos indirectos (el item era parte de un look que se
     * marco como usado). Union nativa porque WearLog.lookId no tiene una
     * relacion JPA mapeada hacia Look.
     */
    @Query(value = """
        SELECT item_id, COUNT(*) FROM (
            SELECT item_id FROM closet_wear_log WHERE item_id IS NOT NULL
            UNION ALL
            SELECT cli.item_id FROM closet_wear_log wl
            JOIN closet_look_item cli ON cli.look_id = wl.look_id
            WHERE wl.look_id IS NOT NULL
        ) t
        GROUP BY item_id
    """, nativeQuery = true)
    List<Object[]> countWearsByItem();
}
