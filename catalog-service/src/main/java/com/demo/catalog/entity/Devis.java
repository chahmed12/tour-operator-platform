package com.demo.catalog.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** Devis persiste : calcul synchrone, identifiant stable et peremption. Immuable apres emission. */
@Entity
@Table(name = "devis")
public class Devis {

    @Id
    @Column(name = "id", length = 36)
    private String id;

    @Column(name = "sejour_id", nullable = false)
    private Long sejourId;

    @Column(name = "destination", nullable = false, length = 100)
    private String destination;

    @Column(name = "date_debut", nullable = false)
    private LocalDate dateDebut;

    @Column(name = "date_fin", nullable = false)
    private LocalDate dateFin;

    @Column(name = "voyageurs", nullable = false)
    private Integer voyageurs;

    @Column(name = "nombre_chambres", nullable = false)
    private Integer nombreChambres;

    @Column(name = "montant_hotel", nullable = false, precision = 12, scale = 2)
    private BigDecimal montantHotel;

    @Column(name = "montant_vol", nullable = false, precision = 12, scale = 2)
    private BigDecimal montantVol;

    @Column(name = "montant_total", nullable = false, precision = 12, scale = 2)
    private BigDecimal montantTotal;

    @Column(name = "cree_le", nullable = false)
    private Instant creeLe;

    @Column(name = "expire_le", nullable = false)
    private Instant expireLe;

    public Devis() {
    }

    public Devis(String id, Long sejourId, String destination, LocalDate dateDebut, LocalDate dateFin,
                 Integer voyageurs, Integer nombreChambres, BigDecimal montantHotel, BigDecimal montantVol,
                 BigDecimal montantTotal, Instant creeLe, Instant expireLe) {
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
        this.creeLe = creeLe;
        this.expireLe = expireLe;
    }

    public String getId() { return id; }
    public Long getSejourId() { return sejourId; }
    public String getDestination() { return destination; }
    public LocalDate getDateDebut() { return dateDebut; }
    public LocalDate getDateFin() { return dateFin; }
    public Integer getVoyageurs() { return voyageurs; }
    public Integer getNombreChambres() { return nombreChambres; }
    public BigDecimal getMontantHotel() { return montantHotel; }
    public BigDecimal getMontantVol() { return montantVol; }
    public BigDecimal getMontantTotal() { return montantTotal; }
    public Instant getCreeLe() { return creeLe; }
    public Instant getExpireLe() { return expireLe; }
}
