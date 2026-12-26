package com.demo.flight.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public class BlocageRequest {
    @NotBlank private String reservationId;
    @NotNull private Long volId;
    @Min(1) private int nombreSieges;
    @NotNull @DecimalMin("0.00") private BigDecimal prixTotal;

    public BlocageRequest() {}
    public BlocageRequest(String reservationId, Long volId, int nombreSieges, BigDecimal prixTotal) {
        this.reservationId = reservationId;
        this.volId = volId;
        this.nombreSieges = nombreSieges;
        this.prixTotal = prixTotal;
    }

    public String getReservationId() { return reservationId; }
    public Long getVolId() { return volId; }
    public int getNombreSieges() { return nombreSieges; }
    public BigDecimal getPrixTotal() { return prixTotal; }
}
