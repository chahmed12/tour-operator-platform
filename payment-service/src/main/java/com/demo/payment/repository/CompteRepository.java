package com.demo.payment.repository;

import com.demo.payment.entity.Compte;
import jakarta.transaction.Transactional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;

@Repository
public interface CompteRepository extends JpaRepository<Compte, Long> {

    boolean existsByNumero(String numero);
    boolean existsByNumeroAndIdNot(String numero, Long id);
    java.util.Optional<Compte> findByNumero(String numero);

    /** Débit atomique conditionnel : protection contre les concurrences sur le solde (défaut V1 #4). */
    @Modifying
    @Transactional
    @Query("update Compte c set c.solde = c.solde - :montant " +
           "where c.numero = :numero and c.solde >= :montant")
    int reserve(String numero, BigDecimal montant);

    @Modifying
    @Transactional
    @Query("update Compte c set c.solde = c.solde + :montant where c.numero = :numero")
    int credit(String numero, BigDecimal montant);
}
