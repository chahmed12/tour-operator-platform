package com.demo.flight.repository;

import com.demo.flight.entity.BlocageVol;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface BlocageVolRepository extends JpaRepository<BlocageVol, Long> {
    Optional<BlocageVol> findByReference(String reference);
    List<BlocageVol> findByReservationId(String reservationId);
    List<BlocageVol> findByStatutAndExpiresAtBefore(BlocageVol.Statut statut, Instant now);
}
