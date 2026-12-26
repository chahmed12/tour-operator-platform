package com.demo.catalog.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public class DevisRequest {

    @NotNull
    private LocalDate dateDebut;

    @NotNull
    private LocalDate dateFin;

    @Min(1)
    private int voyageurs;

    @Min(1)
    private int nombreChambres = 1;

    public DevisRequest() {
    }

    public LocalDate getDateDebut() { return dateDebut; }
    public void setDateDebut(LocalDate dateDebut) { this.dateDebut = dateDebut; }
    public LocalDate getDateFin() { return dateFin; }
    public void setDateFin(LocalDate dateFin) { this.dateFin = dateFin; }
    public int getVoyageurs() { return voyageurs; }
    public void setVoyageurs(int voyageurs) { this.voyageurs = voyageurs; }
    public int getNombreChambres() { return nombreChambres; }
    public void setNombreChambres(int nombreChambres) { this.nombreChambres = nombreChambres; }
}
