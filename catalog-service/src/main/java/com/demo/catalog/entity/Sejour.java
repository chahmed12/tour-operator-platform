package com.demo.catalog.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Sejour du catalogue : destination, fenetre de disponibilite, capacite et prix de reference. */
@Entity
@Table(name = "sejour")
public class Sejour {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Version
    @Column(name = "version")
    private Long version;

    @Column(name = "code", nullable = false, unique = true, length = 50)
    private String code;

    @Column(name = "destination", nullable = false, length = 100)
    private String destination;

    @Column(name = "description", nullable = false)
    private String description;

    @Column(name = "prix_hotel_par_nuit", nullable = false, precision = 12, scale = 2)
    private BigDecimal prixHotelParNuit;

    @Column(name = "prix_vol_par_personne", nullable = false, precision = 12, scale = 2)
    private BigDecimal prixVolParPersonne;

    @Column(name = "capacite_min", nullable = false)
    private Integer capaciteMin;

    @Column(name = "capacite_max", nullable = false)
    private Integer capaciteMax;

    @Column(name = "date_debut_dispo", nullable = false)
    private LocalDate dateDebutDispo;

    @Column(name = "date_fin_dispo", nullable = false)
    private LocalDate dateFinDispo;

    @Column(name = "disponible", nullable = false)
    private boolean disponible;

    public Sejour() {
    }

    public Sejour(Long id, String code, String destination, String description, BigDecimal prixHotelParNuit,
                  BigDecimal prixVolParPersonne, Integer capaciteMin, Integer capaciteMax,
                  LocalDate dateDebutDispo, LocalDate dateFinDispo, boolean disponible) {
        this.id = id;
        this.code = code;
        this.destination = destination;
        this.description = description;
        this.prixHotelParNuit = prixHotelParNuit;
        this.prixVolParPersonne = prixVolParPersonne;
        this.capaciteMin = capaciteMin;
        this.capaciteMax = capaciteMax;
        this.dateDebutDispo = dateDebutDispo;
        this.dateFinDispo = dateFinDispo;
        this.disponible = disponible;
    }

    public Long getId() { return id; }
    public Long getVersion() { return version; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getDestination() { return destination; }
    public void setDestination(String destination) { this.destination = destination; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public BigDecimal getPrixHotelParNuit() { return prixHotelParNuit; }
    public void setPrixHotelParNuit(BigDecimal prixHotelParNuit) { this.prixHotelParNuit = prixHotelParNuit; }
    public BigDecimal getPrixVolParPersonne() { return prixVolParPersonne; }
    public void setPrixVolParPersonne(BigDecimal prixVolParPersonne) { this.prixVolParPersonne = prixVolParPersonne; }
    public Integer getCapaciteMin() { return capaciteMin; }
    public void setCapaciteMin(Integer capaciteMin) { this.capaciteMin = capaciteMin; }
    public Integer getCapaciteMax() { return capaciteMax; }
    public void setCapaciteMax(Integer capaciteMax) { this.capaciteMax = capaciteMax; }
    public LocalDate getDateDebutDispo() { return dateDebutDispo; }
    public void setDateDebutDispo(LocalDate dateDebutDispo) { this.dateDebutDispo = dateDebutDispo; }
    public LocalDate getDateFinDispo() { return dateFinDispo; }
    public void setDateFinDispo(LocalDate dateFinDispo) { this.dateFinDispo = dateFinDispo; }
    public boolean isDisponible() { return disponible; }
    public void setDisponible(boolean disponible) { this.disponible = disponible; }
}
