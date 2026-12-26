package com.demo.booking.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;

public class ReservationRequest {
    private String id;
    @NotBlank private String destination;
    private String sejourId;
    @NotNull private LocalDate dateDebut;
    @NotNull private LocalDate dateFin;
    @Min(1) private int voyageurs;
    @NotNull private Long chambreId;
    @NotNull private Long volId;
    @Min(1) private int nombreChambres = 1;
    @NotBlank private String compteNumero;
    @NotNull @DecimalMin("0.00") private BigDecimal montantHotel;
    @NotNull @DecimalMin("0.00") private BigDecimal montantVol;

    public ReservationRequest() {}

    public String getId() { return id; }
    public String getDestination() { return destination; }
    public String getSejourId() { return sejourId; }
    public LocalDate getDateDebut() { return dateDebut; }
    public LocalDate getDateFin() { return dateFin; }
    public int getVoyageurs() { return voyageurs; }
    public Long getChambreId() { return chambreId; }
    public Long getVolId() { return volId; }
    public int getNombreChambres() { return nombreChambres; }
    public String getCompteNumero() { return compteNumero; }
    public BigDecimal getMontantHotel() { return montantHotel; }
    public BigDecimal getMontantVol() { return montantVol; }
}
