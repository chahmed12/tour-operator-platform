package com.demo.flight.repository;

import com.demo.flight.entity.Vol;
import jakarta.transaction.Transactional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

@Repository
public interface VolRepository extends JpaRepository<Vol, Long> {

    boolean existsByNumero(String numero);
    boolean existsByNumeroAndIdNot(String numero, Long id);

    @Modifying
    @Transactional
    @Query("update Vol v set v.nombreSiegesDisponibles = v.nombreSiegesDisponibles - :n " +
           "where v.id = :id and v.nombreSiegesDisponibles >= :n")
    int decrementStock(Long id, int n);

    @Modifying
    @Transactional
    @Query("update Vol v set v.nombreSiegesDisponibles = v.nombreSiegesDisponibles + :n where v.id = :id")
    int incrementStock(Long id, int n);
}
