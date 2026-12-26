package com.demo.hotel.dto;

import com.demo.hotel.entity.BlocageHotel;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public class BlocageResponse {
    private String reference;
    private String reservationId;
    private Long chambreId;
    private int nombreChambres;
    private LocalDate dateDebut;
    private LocalDate dateFin;
    private int voyageurs;
    private BigDecimal prixTotal;
    private String statut;
    private Instant createdAt;
    private Instant expiresAt;

    public BlocageResponse() {}

    public static BlocageResponse from(BlocageHotel b) {
        BlocageResponse r = new BlocageResponse();
        r.reference = b.getReference();
        r.reservationId = b.getReservationId();
        r.chambreId = b.getChambreId();
        r.nombreChambres = b.getNombreChambres();
        r.dateDebut = b.getDateDebut();
        r.dateFin = b.getDateFin();
        r.voyageurs = b.getVoyageurs();
        r.prixTotal = b.getPrixTotal();
        r.statut = b.getStatut().name();
        r.createdAt = b.getCreatedAt();
        r.expiresAt = b.getExpiresAt();
        return r;
    }

    public String getReference() { return reference; }
    public String getReservationId() { return reservationId; }
    public Long getChambreId() { return chambreId; }
    public int getNombreChambres() { return nombreChambres; }
    public LocalDate getDateDebut() { return dateDebut; }
    public LocalDate getDateFin() { return dateFin; }
    public int getVoyageurs() { return voyageurs; }
    public BigDecimal getPrixTotal() { return prixTotal; }
    public String getStatut() { return statut; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getExpiresAt() { return expiresAt; }
}
