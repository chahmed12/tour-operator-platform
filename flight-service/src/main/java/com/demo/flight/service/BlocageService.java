package com.demo.flight.service;

import com.demo.flight.config.SimulationGuard;
import com.demo.flight.dto.BlocageRequest;
import com.demo.flight.dto.BlocageResponse;
import com.demo.flight.entity.BlocageVol;
import com.demo.flight.exception.ProviderExceptions.FournisseurRefusException;
import com.demo.flight.exception.ProviderExceptions.HoldExpireException;
import com.demo.flight.exception.ProviderExceptions.StockInsuffisantException;
import com.demo.flight.exception.ResourceNotFoundException;
import com.demo.flight.repository.BlocageVolRepository;
import com.demo.flight.repository.VolRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class BlocageService {

    private final BlocageVolRepository repository;
    private final VolRepository volRepository;
    private final SimulationGuard simulation;
    private final long holdTtlSeconds;

    public BlocageService(BlocageVolRepository repository, VolRepository volRepository,
                          SimulationGuard simulation,
                          @Value("${app.provider.hold-ttl-seconds:900}") long holdTtlSeconds) {
        this.repository = repository;
        this.volRepository = volRepository;
        this.simulation = simulation;
        this.holdTtlSeconds = holdTtlSeconds;
    }

    public static String referenceFor(String reservationId) {
        return "VOL-" + reservationId;
    }

    @Transactional
    public BlocageResponse hold(BlocageRequest request) {
        simulation.check("hold");
        String reference = referenceFor(request.getReservationId());
        if (repository.findByReference(reference).isPresent()) {
            throw new StockInsuffisantException("Un blocage existe déjà pour cette réservation");
        }
        int updated = volRepository.decrementStock(request.getVolId(), request.getNombreSieges());
        if (updated == 0) {
            throw new StockInsuffisantException("Sièges insuffisants pour le vol " + request.getVolId());
        }
        Instant now = Instant.now();
        BlocageVol b = new BlocageVol(reference, request.getReservationId(), request.getVolId(),
                request.getNombreSieges(), request.getPrixTotal(), BlocageVol.Statut.BLOQUE,
                now, now.plusSeconds(holdTtlSeconds));
        return BlocageResponse.from(repository.saveAndFlush(b));
    }

    @Transactional
    public BlocageResponse confirm(String reference) {
        simulation.check("confirm");
        BlocageVol b = getByReference(reference);
        if (b.getStatut() == BlocageVol.Statut.CONFIRME) return BlocageResponse.from(b);
        if (b.getStatut() == BlocageVol.Statut.EXPIRE || isExpired(b)) {
            expire(b);
            throw new HoldExpireException("Blocage vol expiré : " + reference);
        }
        if (b.getStatut() != BlocageVol.Statut.BLOQUE) {
            throw new FournisseurRefusException("Transition interdite depuis " + b.getStatut());
        }
        b.setStatut(BlocageVol.Statut.CONFIRME);
        return BlocageResponse.from(b);
    }

    @Transactional
    public BlocageResponse cancel(String reference) {
        simulation.check("cancel");
        BlocageVol b = getByReference(reference);
        if (b.getStatut() == BlocageVol.Statut.ANNULE || b.getStatut() == BlocageVol.Statut.EXPIRE) {
            return BlocageResponse.from(b);
        }
        if (b.getStatut() == BlocageVol.Statut.CONFIRME) {
            throw new FournisseurRefusException("Blocage confirmé : annulation via la réservation");
        }
        b.setStatut(BlocageVol.Statut.ANNULE);
        volRepository.incrementStock(b.getVolId(), b.getNombreSieges());
        return BlocageResponse.from(b);
    }

    public BlocageResponse get(String reference) {
        BlocageVol b = getByReference(reference);
        if (b.getStatut() == BlocageVol.Statut.BLOQUE && isExpired(b)) return expire(b);
        return BlocageResponse.from(b);
    }

    public List<BlocageResponse> findByReservation(String reservationId) {
        return repository.findByReservationId(reservationId).stream().map(BlocageResponse::from).toList();
    }

    @Transactional
    public int expireOutdatedHolds() {
        int count = 0;
        for (BlocageVol b : repository.findByStatutAndExpiresAtBefore(BlocageVol.Statut.BLOQUE, Instant.now())) {
            expire(b);
            count++;
        }
        return count;
    }

    private BlocageResponse expire(BlocageVol b) {
        b.setStatut(BlocageVol.Statut.EXPIRE);
        volRepository.incrementStock(b.getVolId(), b.getNombreSieges());
        return BlocageResponse.from(b);
    }

    private boolean isExpired(BlocageVol b) { return b.getExpiresAt().isBefore(Instant.now()); }

    private BlocageVol getByReference(String reference) {
        return repository.findByReference(reference)
                .orElseThrow(() -> new ResourceNotFoundException("Blocage vol introuvable : " + reference));
    }
}
