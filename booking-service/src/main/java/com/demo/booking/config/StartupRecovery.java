package com.demo.booking.config;

import com.demo.booking.entity.Reservation;
import com.demo.booking.entity.ReservationStatut;
import com.demo.booking.repository.ReservationRepository;
import com.demo.booking.service.SagaOrchestrator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.util.List;

/** Reprise des sagas non terminales après redémarrage (état persisté en H2 fichier). */
@Component
public class StartupRecovery implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(StartupRecovery.class);
    private final ReservationRepository reservations;
    private final SagaOrchestrator orchestrator;

    public StartupRecovery(ReservationRepository reservations, SagaOrchestrator orchestrator) {
        this.reservations = reservations;
        this.orchestrator = orchestrator;
    }

    @Override
    public void run(ApplicationArguments args) {
        List<Reservation> pending = reservations.findByStatutNotIn(List.of(
                ReservationStatut.CONFIRMED, ReservationStatut.CANCELLED,
                ReservationStatut.FAILED, ReservationStatut.INTERVENTION_REQUISE));
        for (Reservation r : pending) {
            log.info("Reprise saga reservationId={} statut={}", r.getId(), r.getStatut());
            orchestrator.schedule(r.getId(), "startup-recovery");
        }
    }
}
