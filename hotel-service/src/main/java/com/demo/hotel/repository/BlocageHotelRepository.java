package com.demo.hotel.repository;

import com.demo.hotel.entity.BlocageHotel;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface BlocageHotelRepository extends JpaRepository<BlocageHotel, Long> {
    Optional<BlocageHotel> findByReference(String reference);
    List<BlocageHotel> findByReservationId(String reservationId);
    List<BlocageHotel> findByStatutAndExpiresAtBefore(BlocageHotel.Statut statut, Instant now);
}
