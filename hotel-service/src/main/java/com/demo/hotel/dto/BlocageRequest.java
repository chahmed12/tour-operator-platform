package com.demo.hotel.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;

public class BlocageRequest {

    @NotBlank
    private String reservationId;
    @NotNull
    private Long chambreId;
    @Min(1)
    private int nombreChambres;
    @NotNull
    private LocalDate dateDebut;
    @NotNull
    private LocalDate dateFin;
    @Min(1)
    private int voyageurs;
    @NotNull
    @DecimalMin("0.00")
    private BigDecimal prixTotal;

    public BlocageRequest() {}

    public BlocageRequest(String reservationId, Long chambreId, int nombreChambres,
                          LocalDate dateDebut, LocalDate dateFin, int voyageurs, BigDecimal prixTotal) {
        this.reservationId = reservationId;
        this.chambreId = chambreId;
        this.nombreChambres = nombreChambres;
        this.dateDebut = dateDebut;
        this.dateFin = dateFin;
        this.voyageurs = voyageurs;
        this.prixTotal = prixTotal;
    }

    public String getReservationId() { return reservationId; }
    public Long getChambreId() { return chambreId; }
    public int getNombreChambres() { return nombreChambres; }
    public LocalDate getDateDebut() { return dateDebut; }
    public LocalDate getDateFin() { return dateFin; }
    public int getVoyageurs() { return voyageurs; }
    public BigDecimal getPrixTotal() { return prixTotal; }
}
