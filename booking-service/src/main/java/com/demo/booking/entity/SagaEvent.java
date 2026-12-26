package com.demo.booking.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "saga_event")
public class SagaEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "reservation_id", nullable = false, length = 80)
    private String reservationId;

    @Column(name = "step", nullable = false, length = 80)
    private String step;

    @Column(name = "outcome", nullable = false, length = 40)
    private String outcome;

    @Column(name = "detail", length = 1000)
    private String detail;

    @Column(name = "correlation_id", length = 120)
    private String correlationId;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    public SagaEvent() {}

    public SagaEvent(String reservationId, String step, String outcome, String detail, String correlationId) {
        this.reservationId = reservationId;
        this.step = step;
        this.outcome = outcome;
        this.detail = detail;
        this.correlationId = correlationId;
        this.occurredAt = Instant.now();
    }

    public Long getId() { return id; }
    public String getReservationId() { return reservationId; }
    public String getStep() { return step; }
    public String getOutcome() { return outcome; }
    public String getDetail() { return detail; }
    public String getCorrelationId() { return correlationId; }
    public Instant getOccurredAt() { return occurredAt; }
}
