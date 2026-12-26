package com.demo.flight.entity;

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
@Table(name = "blocage_vol", indexes = @Index(name = "idx_blocage_reservation", columnList = "reservation_id"))
public class BlocageVol {

    public enum Statut { BLOQUE, CONFIRME, ANNULE, EXPIRE }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "reference", nullable = false, unique = true, length = 80)
    private String reference;

    @Column(name = "reservation_id", nullable = false, length = 80)
    private String reservationId;

    @Column(name = "vol_id", nullable = false)
    private Long volId;

    @Column(name = "nombre_sieges", nullable = false)
    private int nombreSieges;

    @Column(name = "prix_total", nullable = false, precision = 19, scale = 2)
    private BigDecimal prixTotal;

    @Enumerated(EnumType.STRING)
    @Column(name = "statut", nullable = false, length = 20)
    private Statut statut;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public BlocageVol() {}

    public BlocageVol(String reference, String reservationId, Long volId, int nombreSieges,
                      BigDecimal prixTotal, Statut statut, Instant createdAt, Instant expiresAt) {
        this.reference = reference;
        this.reservationId = reservationId;
        this.volId = volId;
        this.nombreSieges = nombreSieges;
        this.prixTotal = prixTotal;
        this.statut = statut;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
        this.updatedAt = createdAt;
    }

    public Long getId() { return id; }
    public String getReference() { return reference; }
    public String getReservationId() { return reservationId; }
    public Long getVolId() { return volId; }
    public int getNombreSieges() { return nombreSieges; }
    public BigDecimal getPrixTotal() { return prixTotal; }
    public Statut getStatut() { return statut; }
    public void setStatut(Statut statut) { this.statut = statut; this.updatedAt = Instant.now(); }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
