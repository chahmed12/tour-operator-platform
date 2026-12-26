package com.demo.booking.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "reservation")
public class Reservation {

    @Id
    @Column(name = "id", length = 80)
    private String id;

    @Version
    @Column(name = "version")
    private Long version;

    @Column(name = "client_id", nullable = false, length = 80)
    private String clientId;

    @Column(name = "sejour_id", length = 80)
    private String sejourId;

    @Column(name = "destination", nullable = false, length = 120)
    private String destination;

    @Column(name = "date_debut", nullable = false)
    private LocalDate dateDebut;

    @Column(name = "date_fin", nullable = false)
    private LocalDate dateFin;

    @Column(name = "voyageurs", nullable = false)
    private int voyageurs;

    @Column(name = "chambre_id")
    private Long chambreId;

    @Column(name = "vol_id")
    private Long volId;

    @Column(name = "nombre_chambres", nullable = false)
    private int nombreChambres;

    @Column(name = "compte_numero", nullable = false, length = 50)
    private String compteNumero;

    @Column(name = "montant_hotel", nullable = false, precision = 19, scale = 2)
    private BigDecimal montantHotel;

    @Column(name = "montant_vol", nullable = false, precision = 19, scale = 2)
    private BigDecimal montantVol;

    @Column(name = "montant_total", nullable = false, precision = 19, scale = 2)
    private BigDecimal montantTotal;

    @Enumerated(EnumType.STRING)
    @Column(name = "statut", nullable = false, length = 40)
    private ReservationStatut statut;

    @Column(name = "hotel_reference", length = 100)
    private String hotelReference;

    @Column(name = "vol_reference", length = 100)
    private String volReference;

    @Column(name = "payment_reference", length = 100)
    private String paymentReference;

    @Column(name = "cancel_requested", nullable = false)
    private boolean cancelRequested;

    @Column(name = "capture_done", nullable = false)
    private boolean captureDone;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Reservation() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public Long getVersion() { return version; }
    public String getClientId() { return clientId; }
    public void setClientId(String clientId) { this.clientId = clientId; }
    public String getSejourId() { return sejourId; }
    public void setSejourId(String sejourId) { this.sejourId = sejourId; }
    public String getDestination() { return destination; }
    public void setDestination(String destination) { this.destination = destination; }
    public LocalDate getDateDebut() { return dateDebut; }
    public void setDateDebut(LocalDate dateDebut) { this.dateDebut = dateDebut; }
    public LocalDate getDateFin() { return dateFin; }
    public void setDateFin(LocalDate dateFin) { this.dateFin = dateFin; }
    public int getVoyageurs() { return voyageurs; }
    public void setVoyageurs(int voyageurs) { this.voyageurs = voyageurs; }
    public Long getChambreId() { return chambreId; }
    public void setChambreId(Long chambreId) { this.chambreId = chambreId; }
    public Long getVolId() { return volId; }
    public void setVolId(Long volId) { this.volId = volId; }
    public int getNombreChambres() { return nombreChambres; }
    public void setNombreChambres(int nombreChambres) { this.nombreChambres = nombreChambres; }
    public String getCompteNumero() { return compteNumero; }
    public void setCompteNumero(String compteNumero) { this.compteNumero = compteNumero; }
    public BigDecimal getMontantHotel() { return montantHotel; }
    public void setMontantHotel(BigDecimal montantHotel) { this.montantHotel = montantHotel; }
    public BigDecimal getMontantVol() { return montantVol; }
    public void setMontantVol(BigDecimal montantVol) { this.montantVol = montantVol; }
    public BigDecimal getMontantTotal() { return montantTotal; }
    public void setMontantTotal(BigDecimal montantTotal) { this.montantTotal = montantTotal; }
    public ReservationStatut getStatut() { return statut; }
    public void setStatut(ReservationStatut statut) {
        ReservationStatut.verify(this.statut, statut);
        this.statut = statut;
        this.updatedAt = Instant.now();
    }
    public String getHotelReference() { return hotelReference; }
    public void setHotelReference(String hotelReference) { this.hotelReference = hotelReference; }
    public String getVolReference() { return volReference; }
    public void setVolReference(String volReference) { this.volReference = volReference; }
    public String getPaymentReference() { return paymentReference; }
    public void setPaymentReference(String paymentReference) { this.paymentReference = paymentReference; }
    public boolean isCancelRequested() { return cancelRequested; }
    public void setCancelRequested(boolean cancelRequested) { this.cancelRequested = cancelRequested; }
    public boolean isCaptureDone() { return captureDone; }
    public void setCaptureDone(boolean captureDone) { this.captureDone = captureDone; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; this.updatedAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
