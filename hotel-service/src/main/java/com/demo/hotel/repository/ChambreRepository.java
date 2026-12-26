package com.demo.hotel.repository;

import com.demo.hotel.entity.Chambre;
import jakarta.transaction.Transactional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

@Repository
public interface ChambreRepository extends JpaRepository<Chambre, Long> {

    /** D?cr?ment atomique conditionnel : emp?che toute sur-r?servation sous concurrence. */
    @Modifying
    @Transactional
    @Query("update Chambre c set c.nombreDisponible = c.nombreDisponible - :n " +
           "where c.id = :id and c.nombreDisponible >= :n")
    int decrementStock(Long id, int n);

    @Modifying
    @Transactional
    @Query("update Chambre c set c.nombreDisponible = c.nombreDisponible + :n where c.id = :id")
    int incrementStock(Long id, int n);
}
