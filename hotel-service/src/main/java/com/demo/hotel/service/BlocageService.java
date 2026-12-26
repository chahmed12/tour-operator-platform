package com.demo.hotel.service;

import com.demo.hotel.config.SimulationGuard;
import com.demo.hotel.dto.BlocageRequest;
import com.demo.hotel.dto.BlocageResponse;
import com.demo.hotel.entity.BlocageHotel;
import com.demo.hotel.exception.ProviderExceptions.FournisseurRefusException;
import com.demo.hotel.exception.ProviderExceptions.HoldExpireException;
import com.demo.hotel.exception.ProviderExceptions.StockInsuffisantException;
import com.demo.hotel.exception.ResourceNotFoundException;
import com.demo.hotel.repository.BlocageHotelRepository;
import com.demo.hotel.repository.ChambreRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Op?rations m?tier du fournisseur h?tel. R?f?rence d?terministe par r?servation. */
@Service
@Transactional(readOnly = true)
public class BlocageService {

    private final BlocageHotelRepository repository;
    private final ChambreRepository chambreRepository;
    private final SimulationGuard simulation;
    private final long holdTtlSeconds;

    public BlocageService(BlocageHotelRepository repository, ChambreRepository chambreRepository,
                          SimulationGuard simulation,
                          @Value("${app.provider.hold-ttl-seconds:900}") long holdTtlSeconds) {
        this.repository = repository;
        this.chambreRepository = chambreRepository;
        this.simulation = simulation;
        this.holdTtlSeconds = holdTtlSeconds;
    }

    public static String referenceFor(String reservationId) {
        return "HOT-" + reservationId;
    }

    @Transactional
    public BlocageResponse hold(BlocageRequest request) {
        simulation.check("hold");
        if (request.getDateFin().isBefore(request.getDateDebut())) {
            throw new FournisseurRefusException("Date de fin ant?rieure ? la date de d?but");
        }
        String reference = referenceFor(request.getReservationId());
        if (repository.findByReference(reference).isPresent()) {
            throw new StockInsuffisantException("Un blocage existe d?j? pour cette r?servation");
        }
        int updated = chambreRepository.decrementStock(request.getChambreId(), request.getNombreChambres());
        if (updated == 0) {
            throw new StockInsuffisantException("Stock h?tel insuffisant pour la chambre " + request.getChambreId());
        }
        Instant now = Instant.now();
        BlocageHotel blocage = new BlocageHotel(reference, request.getReservationId(), request.getChambreId(),
                request.getNombreChambres(), request.getDateDebut(), request.getDateFin(), request.getVoyageurs(),
                request.getPrixTotal(), BlocageHotel.Statut.BLOQUE, now, now.plusSeconds(holdTtlSeconds));
        return BlocageResponse.from(repository.saveAndFlush(blocage));
    }

    @Transactional
    public BlocageResponse confirm(String reference) {
        simulation.check("confirm");
        BlocageHotel b = getByReference(reference);
        if (b.getStatut() == BlocageHotel.Statut.CONFIRME) {
            return BlocageResponse.from(b);
        }
        if (b.getStatut() == BlocageHotel.Statut.EXPIRE || isExpired(b)) {
            expire(b);
            throw new HoldExpireException("Blocage h?tel expir? : " + reference);
        }
        if (b.getStatut() != BlocageHotel.Statut.BLOQUE) {
            throw new FournisseurRefusException("Transition interdite depuis " + b.getStatut());
        }
        b.setStatut(BlocageHotel.Statut.CONFIRME);
        return BlocageResponse.from(b);
    }

    @Transactional
    public BlocageResponse cancel(String reference) {
        simulation.check("cancel");
        BlocageHotel b = getByReference(reference);
        if (b.getStatut() == BlocageHotel.Statut.ANNULE || b.getStatut() == BlocageHotel.Statut.EXPIRE) {
            return BlocageResponse.from(b);
        }
        if (b.getStatut() == BlocageHotel.Statut.CONFIRME) {
            throw new FournisseurRefusException("Blocage confirm? : utiliser une annulation de r?servation");
        }
        b.setStatut(BlocageHotel.Statut.ANNULE);
        chambreRepository.incrementStock(b.getChambreId(), b.getNombreChambres());
        return BlocageResponse.from(b);
    }

    public BlocageResponse get(String reference) {
        BlocageHotel b = getByReference(reference);
        if (b.getStatut() == BlocageHotel.Statut.BLOQUE && isExpired(b)) {
            return expire(b);
        }
        return BlocageResponse.from(b);
    }

    public List<BlocageResponse> findByReservation(String reservationId) {
        return repository.findByReservationId(reservationId).stream().map(BlocageResponse::from).toList();
    }

    @Transactional
    public int expireOutdatedHolds() {
        int count = 0;
        for (BlocageHotel b : repository.findByStatutAndExpiresAtBefore(BlocageHotel.Statut.BLOQUE, Instant.now())) {
            expire(b);
            count++;
        }
        return count;
    }

    private BlocageResponse expire(BlocageHotel b) {
        b.setStatut(BlocageHotel.Statut.EXPIRE);
        chambreRepository.incrementStock(b.getChambreId(), b.getNombreChambres());
        return BlocageResponse.from(b);
    }

    private boolean isExpired(BlocageHotel b) {
        return b.getExpiresAt().isBefore(Instant.now());
    }

    private BlocageHotel getByReference(String reference) {
        return repository.findByReference(reference)
                .orElseThrow(() -> new ResourceNotFoundException("Blocage h?tel introuvable : " + reference));
    }
}
