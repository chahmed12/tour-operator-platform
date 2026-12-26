package com.demo.hotel.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/** Entit? m?tier du microservice H?tel, prot?g?e contre les mises ? jour concurrentes via @Version. */
@Entity
@Table(name = "chambre")
public class Chambre {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Version
    @Column(name = "version")
    private Long version;

    @Column(name = "type", nullable = false, length = 50)
    private String type;

    @Column(name = "capacite", nullable = false)
    private Integer capacite;

    @Column(name = "nombre_disponible", nullable = false)
    private Integer nombreDisponible;

    public Chambre() {
    }

    public Chambre(Long id, String type, Integer capacite, Integer nombreDisponible) {
        this.id = id;
        this.type = type;
        this.capacite = capacite;
        this.nombreDisponible = nombreDisponible;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getVersion() { return version; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public Integer getCapacite() { return capacite; }
    public void setCapacite(Integer capacite) { this.capacite = capacite; }
    public Integer getNombreDisponible() { return nombreDisponible; }
    public void setNombreDisponible(Integer nombreDisponible) { this.nombreDisponible = nombreDisponible; }
}
