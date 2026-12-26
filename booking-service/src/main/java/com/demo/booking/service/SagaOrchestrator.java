package com.demo.booking.service;

import com.demo.booking.entity.Reservation;
import com.demo.booking.entity.ReservationStatut;
import com.demo.booking.exception.BookingExceptions.DefaillancesFournisseurException;
import com.demo.booking.exception.BookingExceptions.ResultatInconnuException;
import com.demo.booking.exception.BookingExceptions.ServiceIndisponibleException;
import com.demo.booking.repository.ReservationRepository;
import com.demo.booking.repository.SagaEventRepository;
import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;

/** Orchestrateur de saga persistant : chaque transition est commitée avant l'appel suivant. */
@Service
public class SagaOrchestrator {

    private static final Logger log = LoggerFactory.getLogger(SagaOrchestrator.class);

    private final ReservationRepository reservations;
    private final SagaEventRepository events;
    private final SupplierClient client;
    private final Executor executor;
    private final int compensationMaxAttempts;
    private final ConcurrentHashMap<String, Boolean> running = new ConcurrentHashMap<>();

    public SagaOrchestrator(ReservationRepository reservations, SagaEventRepository events,
                            SupplierClient client, @Qualifier("sagaExecutor") Executor executor,
                            @Value("${app.saga.compensation-max-attempts:3}") int compensationMaxAttempts) {
        this.reservations = reservations;
        this.events = events;
        this.client = client;
        this.executor = executor;
        this.compensationMaxAttempts = compensationMaxAttempts;
    }

    public void schedule(String reservationId, String correlationId) {
        if (running.putIfAbsent(reservationId, true) != null) return;
        executor.execute(() -> {
            MDC.put("correlationId", correlationId);
            try {
                run(reservationId, correlationId);
            } catch (Exception ex) {
                log.error("Erreur inattendue saga reservationId={}", reservationId, ex);
                event(reservationId, "SAGA", "ERROR", ex.getClass().getSimpleName(), correlationId);
            } finally {
                MDC.remove("correlationId");
                running.remove(reservationId);
            }
        });
    }

    private void run(String id, String corr) {
        for (int i = 0; i < 40; i++) {
            Reservation r = reservations.findById(id).orElse(null);
            if (r == null || r.getStatut().isTerminal() || r.getStatut() == ReservationStatut.INTERVENTION_REQUISE) {
                return;
            }
            if (r.isCancelRequested() && r.getStatut() != ReservationStatut.CANCEL_REQUESTED
                    && r.getStatut() != ReservationStatut.CANCELLED) {
                if (canTransition(r.getStatut(), ReservationStatut.CANCEL_REQUESTED)) {
                    transition(r, ReservationStatut.CANCEL_REQUESTED, "ANNULATION", "DEMANDÉE", corr);
                }
                handleCancellation(r, corr);
                return;
            }
            switch (r.getStatut()) {
                case PENDING -> hotelHold(r, corr);
                case HOTEL_HELD -> flightHold(r, corr);
                case FLIGHT_HELD -> paymentAuthorize(r, corr);
                case PAYMENT_AUTHORIZED -> hotelConfirm(r, corr);
                case HOTEL_CONFIRMED -> flightConfirm(r, corr);
                case FLIGHT_CONFIRMED -> paymentCapture(r, corr);
                case PAYMENT_CAPTURED -> {
                    transition(r, ReservationStatut.CONFIRMED, "SAGA", "OK", "Capture effectuée : point de non-retour", corr);
                    return;
                }
                case COMPENSATING -> {
                    compensate(r, corr);
                    return;
                }
                case COMPENSATION_FAILED -> {
                    transition(r, ReservationStatut.INTERVENTION_REQUISE, "COMPENSATION", "ECHEC", corr);
                    return;
                }
                case CANCEL_REQUESTED -> {
                    handleCancellation(r, corr);
                    return;
                }
                default -> { return; }
            }
        }
    }

    // ---------- Etapes nominales ----------

    private void hotelHold(Reservation r, String corr) {
        String id = r.getId();
        Map<String, Object> body = Map.of(
                "reservationId", id,
                "chambreId", r.getChambreId(),
                "nombreChambres", r.getNombreChambres(),
                "dateDebut", r.getDateDebut().toString(),
                "dateFin", r.getDateFin().toString(),
                "voyageurs", r.getVoyageurs(),
                "prixTotal", r.getMontantHotel());
        try {
            JsonNode res = executeStep("hotel", HttpMethod.POST, "/api/hotel/blocages", body,
                    key(id, "HOTEL_HOLD"), "/api/hotel/blocages/HOT-" + id,
                    Set.of("BLOQUE", "CONFIRME"), r, "HOTEL_HOLD", corr);
            setReference(id, "HOT-" + id, "hotel");
            transition(load(id), ReservationStatut.HOTEL_HELD, "HOTEL_HOLD", "OK",
                    res.path("reference").asText(), corr);
        } catch (RuntimeException ex) {
            onStepFailure(r, ex, corr);
        }
    }

    private void flightHold(Reservation r, String corr) {
        String id = r.getId();
        Map<String, Object> body = Map.of(
                "reservationId", id,
                "volId", r.getVolId(),
                "nombreSieges", r.getVoyageurs(),
                "prixTotal", r.getMontantVol());
        try {
            JsonNode res = executeStep("flight", HttpMethod.POST, "/api/vol/blocages", body,
                    key(id, "FLIGHT_HOLD"), "/api/vol/blocages/VOL-" + id,
                    Set.of("BLOQUE", "CONFIRME"), r, "FLIGHT_HOLD", corr);
            setReference(id, "VOL-" + id, "vol");
            transition(load(id), ReservationStatut.FLIGHT_HELD, "FLIGHT_HOLD", "OK",
                    res.path("reference").asText(), corr);
        } catch (RuntimeException ex) {
            onStepFailure(r, ex, corr);
        }
    }

    private void paymentAuthorize(Reservation r, String corr) {
        String id = r.getId();
        BigDecimal total = r.getMontantHotel().add(r.getMontantVol());
        Map<String, Object> body = Map.of(
                "reservationId", id,
                "compteNumero", r.getCompteNumero(),
                "montant", total);
        try {
            JsonNode res = executeStep("payment", HttpMethod.POST, "/api/paiements/autorisations", body,
                    key(id, "PAYMENT_AUTHORIZE"), "/api/paiements/autorisations/AUT-" + id,
                    Set.of("AUTORISE", "CAPTURE"), r, "PAYMENT_AUTHORIZE", corr);
            setReference(id, "AUT-" + id, "payment");
            transition(load(id), ReservationStatut.PAYMENT_AUTHORIZED, "PAYMENT_AUTHORIZE", "OK",
                    res.path("reference").asText(), corr);
        } catch (RuntimeException ex) {
            onStepFailure(r, ex, corr);
        }
    }

    private void hotelConfirm(Reservation r, String corr) {
        String id = r.getId();
        try {
            executeStep("hotel", HttpMethod.POST, "/api/hotel/blocages/HOT-" + id + "/confirmation", null,
                    key(id, "HOTEL_CONFIRM"), "/api/hotel/blocages/HOT-" + id,
                    Set.of("CONFIRME"), r, "HOTEL_CONFIRM", corr);
            transition(load(id), ReservationStatut.HOTEL_CONFIRMED, "HOTEL_CONFIRM", "OK", "HOT-" + id, corr);
        } catch (RuntimeException ex) {
            onStepFailure(r, ex, corr);
        }
    }

    private void flightConfirm(Reservation r, String corr) {
        String id = r.getId();
        try {
            executeStep("flight", HttpMethod.POST, "/api/vol/blocages/VOL-" + id + "/confirmation", null,
                    key(id, "FLIGHT_CONFIRM"), "/api/vol/blocages/VOL-" + id,
                    Set.of("CONFIRME"), r, "FLIGHT_CONFIRM", corr);
            transition(load(id), ReservationStatut.FLIGHT_CONFIRMED, "FLIGHT_CONFIRM", "OK", "VOL-" + id, corr);
        } catch (RuntimeException ex) {
            onStepFailure(r, ex, corr);
        }
    }

    private void paymentCapture(Reservation r, String corr) {
        String id = r.getId();
        try {
            JsonNode res = executeStep("payment", HttpMethod.POST,
                    "/api/paiements/autorisations/AUT-" + id + "/capture", null,
                    key(id, "PAYMENT_CAPTURE"), "/api/paiements/autorisations/AUT-" + id,
                    Set.of("CAPTURE", "REMBOURSE"), r, "PAYMENT_CAPTURE", corr);
            if ("REMBOURSE".equals(res.path("statut").asText())) {
                transition(load(id), ReservationStatut.INTERVENTION_REQUISE, "PAYMENT_CAPTURE",
                        "REMBOURSE_AVANT_CAPTURE", corr);
                return;
            }
            transition(load(id), ReservationStatut.PAYMENT_CAPTURED, "PAYMENT_CAPTURE", "OK", corr);
            markCaptured(id);
        } catch (RuntimeException ex) {
            onStepFailure(r, ex, corr);
        }
    }

    /** Timeout = résultat inconnu : vérification par référence puis rejeu avec la même clé. */
    private JsonNode executeStep(String instance, HttpMethod method, String path, Object body, String idemKey,
                                 String verifyPath, Set<String> expectedStatuts,
                                 Reservation r, String stepName, String corr) {
        try {
            JsonNode res = client.call(instance, method, path, body, idemKey, corr);
            event(r.getId(), stepName, "OK", "Appel " + instance, corr);
            return res;
        } catch (ResultatInconnuException ex) {
            event(r.getId(), stepName, "RESULTAT_INCONNU", ex.getMessage(), corr);
            JsonNode verified;
            try {
                verified = client.verify(instance, verifyPath, corr);
            } catch (RuntimeException vex) {
                event(r.getId(), stepName, "VERIFICATION_INCONNUE", vex.getMessage(), corr);
                verified = null;
            }
            if (verified != null && expectedStatuts.contains(verified.path("statut").asText())) {
                event(r.getId(), stepName, "VERIFIE_OK", "Résolution par référence", corr);
                return verified;
            }
            // Rejeu idempotent avec exactement la même clé
            JsonNode replay = client.call(instance, method, path, body, idemKey, corr);
            event(r.getId(), stepName, "REJOUEE_OK", "Résolution par rejeu idempotent", corr);
            return replay;
        }
    }

    private void onStepFailure(Reservation r, RuntimeException ex, String corr) {
        log.warn("STEP FAILURE {}", r.getId(), ex);
        String detail = ex.getClass().getSimpleName() + " : " + ex.getMessage();
        event(r.getId(), "SAGA", "ECHEC", detail, corr);
        if (r.getStatut() == ReservationStatut.FLIGHT_CONFIRMED && ex instanceof ResultatInconnuException) {
            // Après la demande de capture, le résultat peut être inconnu : ne jamais compenser à l'aveugle.
            transition(load(r.getId()), ReservationStatut.INTERVENTION_REQUISE,
                    "PAYMENT_CAPTURE", "RESULTAT_INCONNU_APRES_CAPTURE", corr);
            return;
        }
        if (r.getStatut().isBeforeCapture()) {
            compensate(load(r.getId()), corr);
        } else {
            transition(load(r.getId()), ReservationStatut.INTERVENTION_REQUISE, "SAGA", detail, corr);
        }
    }

    // ---------- Compensation & annulation ----------

    private void compensate(Reservation r, String corr) {
        String id = r.getId();
        if (r.getStatut() != ReservationStatut.COMPENSATING) {
            transition(r, ReservationStatut.COMPENSATING, "COMPENSATION", "DEMARRÉE", corr);
        }
        boolean paymentOk = true, flightOk = true, hotelOk = true;
        // Ordre inverse : paiement -> vol -> hôtel
        if (r.getPaymentReference() != null) {
            paymentOk = compensateCall(r, "payment", "/api/paiements/autorisations/"
                    + r.getPaymentReference() + "/annulation", key(id, "COMP_PAYMENT"),
                    "/api/paiements/autorisations/" + r.getPaymentReference(), Set.of("ANNULE"), "COMP_PAYMENT", corr);
        }
        if (r.getVolReference() != null) {
            flightOk = compensateCall(r, "flight", "/api/vol/blocages/"
                    + r.getVolReference() + "/annulation", key(id, "COMP_FLIGHT"),
                    "/api/vol/blocages/" + r.getVolReference(), Set.of("ANNULE", "EXPIRE"), "COMP_FLIGHT", corr);
        }
        if (r.getHotelReference() != null) {
            hotelOk = compensateCall(r, "hotel", "/api/hotel/blocages/"
                    + r.getHotelReference() + "/annulation", key(id, "COMP_HOTEL"),
                    "/api/hotel/blocages/" + r.getHotelReference(), Set.of("ANNULE", "EXPIRE"), "COMP_HOTEL", corr);
        }
        if (paymentOk && flightOk && hotelOk) {
            transition(load(id), ReservationStatut.CANCELLED, "COMPENSATION", "OK", corr);
        } else {
            transition(load(id), ReservationStatut.COMPENSATION_FAILED, "COMPENSATION", "ECHEC_APRES_RETRIES", corr);
            transition(load(id), ReservationStatut.INTERVENTION_REQUISE, "COMPENSATION", "INTERVENTION", corr);
        }
    }

    private void handleCancellation(Reservation r, String corr) {
        String id = r.getId();
        if (r.getStatut() == ReservationStatut.CANCELLED) return;
        if (!r.isCaptureDone()) {
            compensate(r, corr);
            return;
        }
        // Après capture : annuler vol + hôtel, puis rembourser
        boolean ok = true;
        if (r.getVolReference() != null) {
            ok &= compensateCall(r, "flight", "/api/vol/blocages/" + r.getVolReference() + "/annulation",
                    key(id, "CANCEL_FLIGHT"), "/api/vol/blocages/" + r.getVolReference(),
                    Set.of("ANNULE", "EXPIRE"), "CANCEL_FLIGHT", corr);
        }
        if (r.getHotelReference() != null) {
            ok &= compensateCall(r, "hotel", "/api/hotel/blocages/" + r.getHotelReference() + "/annulation",
                    key(id, "CANCEL_HOTEL"), "/api/hotel/blocages/" + r.getHotelReference(),
                    Set.of("ANNULE", "EXPIRE"), "CANCEL_HOTEL", corr);
        }
        if (r.getPaymentReference() != null) {
            ok &= compensateCall(r, "payment", "/api/paiements/autorisations/" + r.getPaymentReference() + "/remboursement",
                    key(id, "CANCEL_REFUND"), "/api/paiements/autorisations/" + r.getPaymentReference(),
                    Set.of("REMBOURSE"), "CANCEL_REFUND", corr);
        }
        if (ok) {
            transition(load(id), ReservationStatut.CANCELLED, "ANNULATION", "OK", corr);
        } else {
            transition(load(id), ReservationStatut.INTERVENTION_REQUISE, "ANNULATION", "ECHEC_APRES_RETRIES", corr);
        }
    }

    private boolean compensateCall(Reservation r, String instance, String path, String idemKey,
                                   String verifyPath, Set<String> expectedStatuts,
                                   String stepName, String corr) {
        for (int attempt = 1; attempt <= compensationMaxAttempts; attempt++) {
            try {
                JsonNode current = client.verify(instance, verifyPath, corr);
                if (current != null && expectedStatuts.contains(current.path("statut").asText())) {
                    event(r.getId(), stepName, "DEJA_EFFECTUE", current.path("statut").asText(), corr);
                    return true;
                }
                executeStep(instance, HttpMethod.POST, path, null, idemKey, verifyPath, expectedStatuts, r, stepName, corr);
                return true;
            } catch (RuntimeException ex) {
                event(r.getId(), stepName, "ECHEC_TENTATIVE_" + attempt, ex.getMessage(), corr);
            }
        }
        event(r.getId(), stepName, "ECHEC_DEFINITIF", "Retries épuisés", corr);
        return false;
    }

    // ---------- Utilitaires transactionnels ----------

    @Transactional
    public void transition(Reservation r, ReservationStatut target, String step, String outcome, String corr) {
        transition(r, target, step, outcome, outcome, corr);
    }

    @Transactional
    public void transition(Reservation r, ReservationStatut target, String step, String outcome, String detail, String corr) {
        if (r.getStatut() == target) {
            event(r.getId(), step, outcome + "_DEJA", detail, corr);
            return;
        }
        r.setStatut(target);
        reservations.saveAndFlush(r);
        event(r.getId(), step, outcome, detail, corr);
    }

    @Transactional
    public void markCaptured(String id) {
        Reservation r = reservations.findById(id).orElseThrow();
        r.setCaptureDone(true);
        reservations.saveAndFlush(r);
    }

    @Transactional
    public void setReference(String id, String reference, String kind) {
        Reservation r = reservations.findById(id).orElseThrow();
        switch (kind) {
            case "hotel" -> r.setHotelReference(reference);
            case "vol" -> r.setVolReference(reference);
            case "payment" -> r.setPaymentReference(reference);
            default -> throw new IllegalArgumentException(kind);
        }
        reservations.saveAndFlush(r);
    }

    @Transactional
    public void event(String reservationId, String step, String outcome, String detail, String corr) {
        events.save(new com.demo.booking.entity.SagaEvent(reservationId, step, outcome, detail, corr));
    }

    @Transactional(readOnly = true)
    public Reservation load(String id) {
        return reservations.findById(id).orElseThrow();
    }

    private boolean canTransition(ReservationStatut from, ReservationStatut to) {
        try {
            ReservationStatut.verify(from, to);
            return true;
        } catch (IllegalStateException ex) {
            return false;
        }
    }

    private String key(String id, String step) {
        return id + ":" + step;
    }
}
