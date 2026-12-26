package com.demo.booking.controller;

import com.demo.booking.common.IdempotencyHelper;
import com.demo.booking.dto.AcceptedResponse;
import com.demo.booking.dto.ReservationPatchRequest;
import com.demo.booking.dto.ReservationRequest;
import com.demo.booking.dto.ReservationResponse;
import com.demo.booking.entity.Reservation;
import com.demo.booking.entity.ReservationStatut;
import com.demo.booking.exception.BookingExceptions.ReservationAnnuleeAvantCreationException;
import com.demo.booking.exception.BookingExceptions.ResourceNotFoundException;
import com.demo.booking.exception.BookingExceptions.TransitionInterditeException;
import com.demo.booking.repository.ReservationRepository;
import com.demo.booking.repository.SagaEventRepository;
import com.demo.booking.service.CurrentUser;
import com.demo.booking.service.SagaOrchestrator;
import jakarta.validation.Valid;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@RestController
@RequestMapping("/api/reservations")
public class ReservationController {

    private static final java.util.Set<ReservationStatut> PATCHABLE =
            java.util.Set.of(ReservationStatut.PENDING, ReservationStatut.HOTEL_HELD, ReservationStatut.FLIGHT_HELD);

    private final ReservationRepository reservations;
    private final SagaEventRepository events;
    private final SagaOrchestrator orchestrator;
    private final IdempotencyHelper idem;

    public ReservationController(ReservationRepository reservations, SagaEventRepository events,
                                 SagaOrchestrator orchestrator, IdempotencyHelper idem) {
        this.reservations = reservations;
        this.events = events;
        this.orchestrator = orchestrator;
        this.idem = idem;
    }

    @PostMapping
    public ResponseEntity<AcceptedResponse> create(@RequestHeader("Idempotency-Key") String key,
                                                   @Valid @RequestBody ReservationRequest request) {
        String hash = idem.hash(request);
        String cached = idem.claim(key, hash);
        if (cached != null) {
            AcceptedResponse body = idem.fromJson(cached, AcceptedResponse.class);
            return ResponseEntity.status(HttpStatus.ACCEPTED)
                    .header("Location", body.getLocation()).body(body);
        }
        try {
            String id = (request.getId() == null || request.getId().isBlank())
                    ? UUID.randomUUID().toString() : request.getId();
            reservations.findById(id).ifPresent(existing -> {
                if (existing.getStatut() == ReservationStatut.CANCELLED && existing.getCreatedAt() != null
                        && Boolean.TRUE.equals(existing.isCancelRequested())) {
                    throw new ReservationAnnuleeAvantCreationException(
                            "Réservation annulée avant la réception de la demande d'origine : " + id);
                }
                throw new TransitionInterditeException("Réservation déjà existante : " + id);
            });
            if (request.getDateFin().isBefore(request.getDateDebut())) {
                throw new IllegalArgumentException("Date de fin antérieure à la date de début");
            }
            Reservation r = new Reservation();
            r.setId(id);
            r.setClientId(CurrentUser.clientId());
            r.setSejourId(request.getSejourId());
            r.setDestination(request.getDestination());
            r.setDateDebut(request.getDateDebut());
            r.setDateFin(request.getDateFin());
            r.setVoyageurs(request.getVoyageurs());
            r.setChambreId(request.getChambreId());
            r.setVolId(request.getVolId());
            r.setNombreChambres(request.getNombreChambres());
            r.setCompteNumero(request.getCompteNumero());
            r.setMontantHotel(request.getMontantHotel());
            r.setMontantVol(request.getMontantVol());
            r.setMontantTotal(request.getMontantHotel().add(request.getMontantVol()));
            r.setStatut(ReservationStatut.PENDING);
            r.setCreatedAt(Instant.now());
            reservations.saveAndFlush(r);
            String corr = MDC.get("correlationId");
            orchestrator.event(id, "RESERVATION", "CREEE", "Saga démarrée", corr);
            String location = "/api/reservations/" + id;
            AcceptedResponse body = new AcceptedResponse(id, "PENDING", location);
            idem.complete(key, idem.toJson(body));
            orchestrator.schedule(id, corr == null ? UUID.randomUUID().toString() : corr);
            return ResponseEntity.status(HttpStatus.ACCEPTED).header("Location", location).body(body);
        } catch (RuntimeException ex) {
            idem.release(key);
            throw ex;
        }
    }

    @GetMapping("/{id}")
    public ReservationResponse get(@PathVariable String id) {
        Reservation r = findOwned(id);
        return ReservationResponse.from(r, events.findByReservationIdOrderByIdAsc(id));
    }

    /** Cloisonnement : un client ne voit que ses reservations ; celles des autres sont introuvables (404). */
    private Reservation findOwned(String id) {
        Reservation r = reservations.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Réservation introuvable : " + id));
        if (!r.getClientId().equals(CurrentUser.clientId())) {
            throw new ResourceNotFoundException("Réservation introuvable : " + id);
        }
        return r;
    }

    @PatchMapping("/{id}")
    public ReservationResponse patch(@PathVariable String id,
                                     @Valid @RequestBody ReservationPatchRequest patch) {
        Reservation r = findOwned(id);
        if (!PATCHABLE.contains(r.getStatut())) {
            throw new TransitionInterditeException(
                    "Modification interdite après engagement (statut " + r.getStatut() + ")");
        }
        if (patch.getDateDebut() != null) r.setDateDebut(patch.getDateDebut());
        if (patch.getDateFin() != null) r.setDateFin(patch.getDateFin());
        if (patch.getVoyageurs() != null) r.setVoyageurs(patch.getVoyageurs());
        if (patch.getChambreId() != null) r.setChambreId(patch.getChambreId());
        if (patch.getVolId() != null) r.setVolId(patch.getVolId());
        if (patch.getCompteNumero() != null) r.setCompteNumero(patch.getCompteNumero());
        if (r.getDateFin().isBefore(r.getDateDebut())) {
            throw new IllegalArgumentException("Date de fin antérieure à la date de début");
        }
        reservations.saveAndFlush(r);
        orchestrator.event(id, "PATCH", "OK", "Modification avant capture", MDC.get("correlationId"));
        return ReservationResponse.from(r, events.findByReservationIdOrderByIdAsc(id));
    }

    @PostMapping("/{id}/annulation")
    public ReservationResponse cancel(@PathVariable String id,
                                      @RequestHeader("Idempotency-Key") String key) {
        idem.claim("cancel:" + id, key, idem.hash(key));
        String clientId = CurrentUser.clientId();
        Reservation r = reservations.findById(id).orElseGet(() -> {
            // Tomstone : une annulation reçue avant la demande d'origine empêche sa création tardive
            Reservation tomb = new Reservation();
            tomb.setId(id);
            tomb.setClientId(clientId);
            tomb.setDestination("ANNULATION_AVANT_CREATION");
            tomb.setDateDebut(java.time.LocalDate.of(2099, 1, 1));
            tomb.setDateFin(java.time.LocalDate.of(2099, 1, 2));
            tomb.setVoyageurs(1);
            tomb.setNombreChambres(1);
            tomb.setCompteNumero("NONE");
            tomb.setMontantHotel(BigDecimal.ZERO);
            tomb.setMontantVol(BigDecimal.ZERO);
            tomb.setMontantTotal(BigDecimal.ZERO);
            tomb.setStatut(ReservationStatut.PENDING);
            tomb.setCreatedAt(Instant.now());
            tomb.setCancelRequested(true);
            reservations.saveAndFlush(tomb);
            return tomb;
        });
        if (!r.getClientId().equals(clientId)) {
            throw new ResourceNotFoundException("Réservation introuvable : " + id);
        }
        String corr = MDC.get("correlationId");
        if (r.getStatut() != ReservationStatut.CANCELLED
                && r.getStatut() != ReservationStatut.CANCEL_REQUESTED
                && r.getStatut() != ReservationStatut.INTERVENTION_REQUISE) {
            if (ReservationStatut.verifyAllowed(r.getStatut(), ReservationStatut.CANCEL_REQUESTED)) {
                r.setStatut(ReservationStatut.CANCEL_REQUESTED);
                reservations.saveAndFlush(r);
            }
            orchestrator.event(id, "ANNULATION", "DEMANDÉE", corr, corr);
            orchestrator.schedule(id, corr == null ? UUID.randomUUID().toString() : corr);
        }
        return ReservationResponse.from(reservations.findById(id).orElseThrow(),
                events.findByReservationIdOrderByIdAsc(id));
    }

    @PostMapping("/{id}/reprendre")
    public ReservationResponse resume(@PathVariable String id) {
        Reservation r = findOwned(id);
        String corr = MDC.get("correlationId");
        orchestrator.event(id, "REPRISE", "DEMANDÉE", "Reprise manuelle de la saga", corr);
        orchestrator.schedule(id, corr == null ? UUID.randomUUID().toString() : corr);
        return ReservationResponse.from(r, events.findByReservationIdOrderByIdAsc(id));
    }
}
