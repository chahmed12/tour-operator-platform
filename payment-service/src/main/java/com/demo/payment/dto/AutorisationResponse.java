package com.demo.payment.dto;

import com.demo.payment.entity.Autorisation;

import java.math.BigDecimal;
import java.time.Instant;

public class AutorisationResponse {
    private String reference;
    private String reservationId;
    private String compteNumero;
    private BigDecimal montant;
    private String statut;
    private Instant createdAt;
    private Instant updatedAt;

    public AutorisationResponse() {}

    public static AutorisationResponse from(Autorisation a) {
        AutorisationResponse r = new AutorisationResponse();
        r.reference = a.getReference();
        r.reservationId = a.getReservationId();
        r.compteNumero = a.getCompteNumero();
        r.montant = a.getMontant();
        r.statut = a.getStatut().name();
        r.createdAt = a.getCreatedAt();
        r.updatedAt = a.getUpdatedAt();
        return r;
    }

    public String getReference() { return reference; }
    public String getReservationId() { return reservationId; }
    public String getCompteNumero() { return compteNumero; }
    public BigDecimal getMontant() { return montant; }
    public String getStatut() { return statut; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
