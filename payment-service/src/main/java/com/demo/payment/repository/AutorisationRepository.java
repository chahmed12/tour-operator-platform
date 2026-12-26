package com.demo.payment.repository;

import com.demo.payment.entity.Autorisation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AutorisationRepository extends JpaRepository<Autorisation, Long> {
    Optional<Autorisation> findByReference(String reference);
    Optional<Autorisation> findByReservationId(String reservationId);
}
