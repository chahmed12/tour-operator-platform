package com.demo.payment.service;

import com.demo.payment.config.SimulationGuard;
import com.demo.payment.dto.AutorisationRequest;
import com.demo.payment.dto.AutorisationResponse;
import com.demo.payment.entity.Autorisation;
import com.demo.payment.exception.ProviderExceptions.PaiementRefusException;
import com.demo.payment.exception.ProviderExceptions.SoldeInsuffisantException;
import com.demo.payment.exception.ProviderExceptions.TransitionInterditeException;
import com.demo.payment.exception.ResourceNotFoundException;
import com.demo.payment.repository.AutorisationRepository;
import com.demo.payment.repository.CompteRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/** Service interne simulé d'autorisation, capture, annulation et remboursement. */
@Service
@Transactional(readOnly = true)
public class AutorisationService {

    private final AutorisationRepository repository;
    private final CompteRepository compteRepository;
    private final SimulationGuard simulation;

    public AutorisationService(AutorisationRepository repository, CompteRepository compteRepository,
                               SimulationGuard simulation) {
        this.repository = repository;
        this.compteRepository = compteRepository;
        this.simulation = simulation;
    }

    public static String referenceFor(String reservationId) { return "AUT-" + reservationId; }

    @Transactional
    public AutorisationResponse authorize(AutorisationRequest request) {
        simulation.check("authorize");
        String reference = referenceFor(request.getReservationId());
        if (repository.findByReference(reference).isPresent()) {
            throw new PaiementRefusException("Une autorisation existe déjà pour cette réservation");
        }
        if (compteRepository.findByNumero(request.getCompteNumero()).isEmpty()) {
            throw new ResourceNotFoundException("Compte introuvable : " + request.getCompteNumero());
        }
        int updated = compteRepository.reserve(request.getCompteNumero(), request.getMontant());
        if (updated == 0) {
            throw new SoldeInsuffisantException("Solde insuffisant pour le compte " + request.getCompteNumero());
        }
        Autorisation a = new Autorisation(reference, request.getReservationId(), request.getCompteNumero(),
                request.getMontant(), Autorisation.Statut.AUTORISE, Instant.now());
        return AutorisationResponse.from(repository.saveAndFlush(a));
    }

    @Transactional
    public AutorisationResponse capture(String reference) {
        simulation.check("capture");
        Autorisation a = getEntity(reference);
        if (a.getStatut() == Autorisation.Statut.CAPTURE) return AutorisationResponse.from(a);
        if (a.getStatut() != Autorisation.Statut.AUTORISE) {
            throw new TransitionInterditeException("Capture interdite depuis " + a.getStatut());
        }
        a.setStatut(Autorisation.Statut.CAPTURE);
        return AutorisationResponse.from(a);
    }

    @Transactional
    public AutorisationResponse cancel(String reference) {
        simulation.check("cancel");
        Autorisation a = getEntity(reference);
        if (a.getStatut() == Autorisation.Statut.ANNULE) return AutorisationResponse.from(a);
        if (a.getStatut() != Autorisation.Statut.AUTORISE) {
            throw new TransitionInterditeException("Annulation d'autorisation interdite depuis " + a.getStatut());
        }
        compteRepository.credit(a.getCompteNumero(), a.getMontant());
        a.setStatut(Autorisation.Statut.ANNULE);
        return AutorisationResponse.from(a);
    }

    @Transactional
    public AutorisationResponse refund(String reference) {
        simulation.check("refund");
        Autorisation a = getEntity(reference);
        if (a.getStatut() == Autorisation.Statut.REMBOURSE) return AutorisationResponse.from(a);
        if (a.getStatut() != Autorisation.Statut.CAPTURE) {
            throw new TransitionInterditeException("Remboursement interdit depuis " + a.getStatut());
        }
        compteRepository.credit(a.getCompteNumero(), a.getMontant());
        a.setStatut(Autorisation.Statut.REMBOURSE);
        return AutorisationResponse.from(a);
    }

    public AutorisationResponse get(String reference) {
        return AutorisationResponse.from(getEntity(reference));
    }

    private Autorisation getEntity(String reference) {
        return repository.findByReference(reference)
                .orElseThrow(() -> new ResourceNotFoundException("Autorisation introuvable : " + reference));
    }
}
