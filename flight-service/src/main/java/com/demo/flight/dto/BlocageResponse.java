package com.demo.flight.dto;

import com.demo.flight.entity.BlocageVol;

import java.math.BigDecimal;
import java.time.Instant;

public class BlocageResponse {
    private String reference;
    private String reservationId;
    private Long volId;
    private int nombreSieges;
    private BigDecimal prixTotal;
    private String statut;
    private Instant createdAt;
    private Instant expiresAt;

    public BlocageResponse() {}

    public static BlocageResponse from(BlocageVol b) {
        BlocageResponse r = new BlocageResponse();
        r.reference = b.getReference();
        r.reservationId = b.getReservationId();
        r.volId = b.getVolId();
        r.nombreSieges = b.getNombreSieges();
        r.prixTotal = b.getPrixTotal();
        r.statut = b.getStatut().name();
        r.createdAt = b.getCreatedAt();
        r.expiresAt = b.getExpiresAt();
        return r;
    }

    public String getReference() { return reference; }
    public String getReservationId() { return reservationId; }
    public Long getVolId() { return volId; }
    public int getNombreSieges() { return nombreSieges; }
    public BigDecimal getPrixTotal() { return prixTotal; }
    public String getStatut() { return statut; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getExpiresAt() { return expiresAt; }
}
