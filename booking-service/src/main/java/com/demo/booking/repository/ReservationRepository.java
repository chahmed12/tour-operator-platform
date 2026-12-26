package com.demo.booking.repository;

import com.demo.booking.entity.Reservation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ReservationRepository extends JpaRepository<Reservation, String> {
    List<Reservation> findByStatutNotIn(List<com.demo.booking.entity.ReservationStatut> statuts);
}
