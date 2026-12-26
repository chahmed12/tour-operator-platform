package com.demo.hotel.entity;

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
import java.time.LocalDate;

@Entity
@Table(name = "blocage_hotel", indexes = @Index(name = "idx_blocage_reservation", columnList = "reservation_id"))
public class BlocageHotel {

    public enum Statut { BLOQUE, CONFIRME, ANNULE, EXPIRE }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "reference", nullable = false, unique = true, length = 80)
    private String reference;

    @Column(name = "reservation_id", nullable = false, length = 80)
    private String reservationId;

    @Column(name = "chambre_id", nullable = false)
    private Long chambreId;

    @Column(name = "nombre_chambres", nullable = false)
    private int nombreChambres;

    @Column(name = "date_debut", nullable = false)
    private LocalDate dateDebut;

    @Column(name = "date_fin", nullable = false)
    private LocalDate dateFin;

    @Column(name = "voyageurs", nullable = false)
    private int voyageurs;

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

    public BlocageHotel() {}

    public BlocageHotel(String reference, String reservationId, Long chambreId, int nombreChambres,
                        LocalDate dateDebut, LocalDate dateFin, int voyageurs, BigDecimal prixTotal,
                        Statut statut, Instant createdAt, Instant expiresAt) {
        this.reference = reference;
        this.reservationId = reservationId;
        this.chambreId = chambreId;
        this.nombreChambres = nombreChambres;
        this.dateDebut = dateDebut;
        this.dateFin = dateFin;
        this.voyageurs = voyageurs;
        this.prixTotal = prixTotal;
        this.statut = statut;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
        this.updatedAt = createdAt;
    }

    public Long getId() { return id; }
    public String getReference() { return reference; }
    public String getReservationId() { return reservationId; }
    public Long getChambreId() { return chambreId; }
    public int getNombreChambres() { return nombreChambres; }
    public LocalDate getDateDebut() { return dateDebut; }
    public LocalDate getDateFin() { return dateFin; }
    public int getVoyageurs() { return voyageurs; }
    public BigDecimal getPrixTotal() { return prixTotal; }
    public Statut getStatut() { return statut; }
    public void setStatut(Statut statut) { this.statut = statut; this.updatedAt = Instant.now(); }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
