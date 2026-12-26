package com.demo.booking.dto;

import jakarta.validation.constraints.Min;

import java.time.LocalDate;

public class ReservationPatchRequest {
    private LocalDate dateDebut;
    private LocalDate dateFin;
    @Min(1) private Integer voyageurs;
    private Long chambreId;
    private Long volId;
    private String compteNumero;

    public LocalDate getDateDebut() { return dateDebut; }
    public LocalDate getDateFin() { return dateFin; }
    public Integer getVoyageurs() { return voyageurs; }
    public Long getChambreId() { return chambreId; }
    public Long getVolId() { return volId; }
    public String getCompteNumero() { return compteNumero; }
}
