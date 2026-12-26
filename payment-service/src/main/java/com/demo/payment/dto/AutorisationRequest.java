package com.demo.payment.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public class AutorisationRequest {
    @NotBlank private String reservationId;
    @NotBlank private String compteNumero;
    @NotNull @DecimalMin("0.01") private BigDecimal montant;

    public AutorisationRequest() {}
    public AutorisationRequest(String reservationId, String compteNumero, BigDecimal montant) {
        this.reservationId = reservationId;
        this.compteNumero = compteNumero;
        this.montant = montant;
    }

    public String getReservationId() { return reservationId; }
    public String getCompteNumero() { return compteNumero; }
    public BigDecimal getMontant() { return montant; }
}
