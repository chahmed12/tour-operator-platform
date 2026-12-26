package com.demo.catalog.dto;

import com.demo.catalog.entity.Sejour;

import java.math.BigDecimal;
import java.time.LocalDate;

public class SejourResponse {

    private final Long id;
    private final String code;
    private final String destination;
    private final String description;
    private final BigDecimal prixHotelParNuit;
    private final BigDecimal prixVolParPersonne;
    private final Integer capaciteMin;
    private final Integer capaciteMax;
    private final LocalDate dateDebutDispo;
    private final LocalDate dateFinDispo;
    private final boolean disponible;

    public SejourResponse(Long id, String code, String destination, String description,
                           BigDecimal prixHotelParNuit, BigDecimal prixVolParPersonne,
                           Integer capaciteMin, Integer capaciteMax,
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

    public static SejourResponse from(Sejour s) {
        return new SejourResponse(s.getId(), s.getCode(), s.getDestination(), s.getDescription(),
                s.getPrixHotelParNuit(), s.getPrixVolParPersonne(), s.getCapaciteMin(), s.getCapaciteMax(),
                s.getDateDebutDispo(), s.getDateFinDispo(), s.isDisponible());
    }

    public Long getId() { return id; }
    public String getCode() { return code; }
    public String getDestination() { return destination; }
    public String getDescription() { return description; }
    public BigDecimal getPrixHotelParNuit() { return prixHotelParNuit; }
    public BigDecimal getPrixVolParPersonne() { return prixVolParPersonne; }
    public Integer getCapaciteMin() { return capaciteMin; }
    public Integer getCapaciteMax() { return capaciteMax; }
    public LocalDate getDateDebutDispo() { return dateDebutDispo; }
    public LocalDate getDateFinDispo() { return dateFinDispo; }
    public boolean isDisponible() { return disponible; }
}
