package com.demo.booking.repository;

import com.demo.booking.entity.SagaEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SagaEventRepository extends JpaRepository<SagaEvent, Long> {
    List<SagaEvent> findByReservationIdOrderByIdAsc(String reservationId);
}
