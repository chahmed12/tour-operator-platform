package com.demo.catalog.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public class DevisResponse {

    private final String id;
    private final Long sejourId;
    private final String destination;
    private final LocalDate dateDebut;
    private final LocalDate dateFin;
    private final int voyageurs;
    private final int nombreChambres;
    private final BigDecimal montantHotel;
    private final BigDecimal montantVol;
    private final BigDecimal montantTotal;
    private final String devise;
    private final String statut;
    private final Instant creeLe;
    private final Instant expireLe;
    private final Long chambreIdSuggeree;
    private final Long volIdSuggere;

    public DevisResponse(String id, Long sejourId, String destination, LocalDate dateDebut, LocalDate dateFin,
                         int voyageurs, int nombreChambres, BigDecimal montantHotel, BigDecimal montantVol,
                         BigDecimal montantTotal, String devise, String statut, Instant creeLe, Instant expireLe,
                         Long chambreIdSuggeree, Long volIdSuggere) {
        this.id = id;
        this.sejourId = sejourId;
        this.destination = destination;
        this.dateDebut = dateDebut;
        this.dateFin = dateFin;
        this.voyageurs = voyageurs;
        this.nombreChambres = nombreChambres;
        this.montantHotel = montantHotel;
        this.montantVol = montantVol;
        this.montantTotal = montantTotal;
        this.devise = devise;
        this.statut = statut;
        this.creeLe = creeLe;
        this.expireLe = expireLe;
        this.chambreIdSuggeree = chambreIdSuggeree;
        this.volIdSuggere = volIdSuggere;
    }

    public String getId() { return id; }
    public Long getSejourId() { return sejourId; }
    public String getDestination() { return destination; }
    public LocalDate getDateDebut() { return dateDebut; }
    public LocalDate getDateFin() { return dateFin; }
    public int getVoyageurs() { return voyageurs; }
    public int getNombreChambres() { return nombreChambres; }
    public BigDecimal getMontantHotel() { return montantHotel; }
    public BigDecimal getMontantVol() { return montantVol; }
    public BigDecimal getMontantTotal() { return montantTotal; }
    public String getDevise() { return devise; }
    public String getStatut() { return statut; }
    public Instant getCreeLe() { return creeLe; }
    public Instant getExpireLe() { return expireLe; }
    public Long getChambreIdSuggeree() { return chambreIdSuggeree; }
    public Long getVolIdSuggere() { return volIdSuggere; }
}
