package com.demo.payment.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "autorisation", indexes = @Index(name = "idx_aut_reservation", columnList = "reservation_id"))
public class Autorisation {

    public enum Statut { AUTORISE, CAPTURE, ANNULE, REMBOURSE }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "reference", nullable = false, unique = true, length = 80)
    private String reference;

    @Column(name = "reservation_id", nullable = false, length = 80)
    private String reservationId;

    @Column(name = "compte_numero", nullable = false, length = 50)
    private String compteNumero;

    @Column(name = "montant", nullable = false, precision = 19, scale = 2)
    private BigDecimal montant;

    @Enumerated(EnumType.STRING)
    @Column(name = "statut", nullable = false, length = 20)
    private Statut statut;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Autorisation() {}

    public Autorisation(String reference, String reservationId, String compteNumero,
                        BigDecimal montant, Statut statut, Instant now) {
        this.reference = reference;
        this.reservationId = reservationId;
        this.compteNumero = compteNumero;
        this.montant = montant;
        this.statut = statut;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public Long getId() { return id; }
    public String getReference() { return reference; }
    public String getReservationId() { return reservationId; }
    public String getCompteNumero() { return compteNumero; }
    public BigDecimal getMontant() { return montant; }
    public Statut getStatut() { return statut; }
    public void setStatut(Statut statut) { this.statut = statut; this.updatedAt = Instant.now(); }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
