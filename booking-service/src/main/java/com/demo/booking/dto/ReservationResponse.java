package com.demo.booking.dto;

import com.demo.booking.entity.Reservation;
import com.demo.booking.entity.SagaEvent;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public class ReservationResponse {
    private String id;
    private String clientId;
    private String sejourId;
    private String destination;
    private LocalDate dateDebut;
    private LocalDate dateFin;
    private int voyageurs;
    private Long chambreId;
    private Long volId;
    private int nombreChambres;
    private String compteNumero;
    private BigDecimal montantHotel;
    private BigDecimal montantVol;
    private BigDecimal montantTotal;
    private String statut;
    private String hotelReference;
    private String volReference;
    private String paymentReference;
    private boolean cancelRequested;
    private Instant createdAt;
    private Instant updatedAt;
    private List<SagaEventResponse> historique;

    public static ReservationResponse from(Reservation r, List<SagaEvent> events) {
        ReservationResponse d = new ReservationResponse();
        d.id = r.getId();
        d.clientId = r.getClientId();
        d.sejourId = r.getSejourId();
        d.destination = r.getDestination();
        d.dateDebut = r.getDateDebut();
        d.dateFin = r.getDateFin();
        d.voyageurs = r.getVoyageurs();
        d.chambreId = r.getChambreId();
        d.volId = r.getVolId();
        d.nombreChambres = r.getNombreChambres();
        d.compteNumero = r.getCompteNumero();
        d.montantHotel = r.getMontantHotel();
        d.montantVol = r.getMontantVol();
        d.montantTotal = r.getMontantTotal();
        d.statut = r.getStatut().name();
        d.hotelReference = r.getHotelReference();
        d.volReference = r.getVolReference();
        d.paymentReference = r.getPaymentReference();
        d.cancelRequested = r.isCancelRequested();
        d.createdAt = r.getCreatedAt();
        d.updatedAt = r.getUpdatedAt();
        d.historique = events.stream().map(SagaEventResponse::from).toList();
        return d;
    }

    public String getId() { return id; }
    public String getClientId() { return clientId; }
    public String getSejourId() { return sejourId; }
    public String getDestination() { return destination; }
    public LocalDate getDateDebut() { return dateDebut; }
    public LocalDate getDateFin() { return dateFin; }
    public int getVoyageurs() { return voyageurs; }
    public Long getChambreId() { return chambreId; }
    public Long getVolId() { return volId; }
    public int getNombreChambres() { return nombreChambres; }
    public String getCompteNumero() { return compteNumero; }
    public BigDecimal getMontantHotel() { return montantHotel; }
    public BigDecimal getMontantVol() { return montantVol; }
    public BigDecimal getMontantTotal() { return montantTotal; }
    public String getStatut() { return statut; }
    public String getHotelReference() { return hotelReference; }
    public String getVolReference() { return volReference; }
    public String getPaymentReference() { return paymentReference; }
    public boolean isCancelRequested() { return cancelRequested; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public List<SagaEventResponse> getHistorique() { return historique; }

    public static class SagaEventResponse {
        private String step;
        private String outcome;
        private String detail;
        private String correlationId;
        private Instant occurredAt;

        public static SagaEventResponse from(SagaEvent e) {
            SagaEventResponse r = new SagaEventResponse();
            r.step = e.getStep();
            r.outcome = e.getOutcome();
            r.detail = e.getDetail();
            r.correlationId = e.getCorrelationId();
            r.occurredAt = e.getOccurredAt();
            return r;
        }
        public String getStep() { return step; }
        public String getOutcome() { return outcome; }
        public String getDetail() { return detail; }
        public String getCorrelationId() { return correlationId; }
        public Instant getOccurredAt() { return occurredAt; }
    }
}
