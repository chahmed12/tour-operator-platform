package com.demo.catalog.service;

import com.demo.catalog.dto.DevisRequest;
import com.demo.catalog.dto.DevisResponse;
import com.demo.catalog.entity.Devis;
import com.demo.catalog.entity.Sejour;
import com.demo.catalog.exception.CatalogExceptions.DevisInvalideException;
import com.demo.catalog.exception.CatalogExceptions.ResourceNotFoundException;
import com.demo.catalog.repository.DevisRepository;
import com.demo.catalog.repository.SejourRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

@Service
public class DevisService {

    private static final String DEVISE = "EUR";

    private final SejourRepository sejours;
    private final DevisRepository devis;
    private final long validiteHeures;
    private final Long chambreIdSuggeree;
    private final Long volIdSuggere;

    public DevisService(SejourRepository sejours, DevisRepository devis,
                        @Value("${app.devis.validite-heures:24}") long validiteHeures,
                        @Value("${app.demo.chambre-id:1}") Long chambreIdSuggeree,
                        @Value("${app.demo.vol-id:1}") Long volIdSuggere) {
        this.sejours = sejours;
        this.devis = devis;
        this.validiteHeures = validiteHeures;
        this.chambreIdSuggeree = chambreIdSuggeree;
        this.volIdSuggere = volIdSuggere;
    }

    @Transactional
    public DevisResponse creer(Long sejourId, DevisRequest request) {
        Sejour sejour = sejours.findById(sejourId)
                .orElseThrow(() -> new ResourceNotFoundException("Sejour " + sejourId + " introuvable"));

        if (!sejour.isDisponible()) {
            throw new DevisInvalideException("Sejour non disponible a la reservation");
        }
        if (!request.getDateFin().isAfter(request.getDateDebut())) {
            throw new DevisInvalideException("dateFin doit etre posterieure a dateDebut");
        }
        if (request.getDateDebut().isBefore(LocalDate.now())) {
            throw new DevisInvalideException("dateDebut ne peut pas etre dans le passe");
        }
        if (request.getDateDebut().isBefore(sejour.getDateDebutDispo())
                || request.getDateFin().isAfter(sejour.getDateFinDispo())) {
            throw new DevisInvalideException("Dates hors de la fenetre de disponibilite du sejour");
        }
        if (request.getVoyageurs() < sejour.getCapaciteMin() || request.getVoyageurs() > sejour.getCapaciteMax()) {
            throw new DevisInvalideException("Nombre de voyageurs incompatible avec la capacite du sejour");
        }

        long nuits = ChronoUnit.DAYS.between(request.getDateDebut(), request.getDateFin());
        BigDecimal montantHotel = sejour.getPrixHotelParNuit()
                .multiply(BigDecimal.valueOf(nuits))
                .multiply(BigDecimal.valueOf(request.getNombreChambres()))
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal montantVol = sejour.getPrixVolParPersonne()
                .multiply(BigDecimal.valueOf(request.getVoyageurs()))
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal montantTotal = montantHotel.add(montantVol).setScale(2, RoundingMode.HALF_UP);

        Instant maintenant = Instant.now();
        Devis entity = new Devis(UUID.randomUUID().toString(), sejour.getId(), sejour.getDestination(),
                request.getDateDebut(), request.getDateFin(), request.getVoyageurs(),
                request.getNombreChambres(), montantHotel, montantVol, montantTotal,
                maintenant, maintenant.plus(Duration.ofHours(validiteHeures)));
        devis.save(entity);

        return toResponse(entity);
    }

    @Transactional(readOnly = true)
    public DevisResponse consulter(String id) {
        return devis.findById(id).map(this::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Devis " + id + " introuvable"));
    }

    private DevisResponse toResponse(Devis d) {
        String statut = Instant.now().isAfter(d.getExpireLe()) ? "EXPIRE" : "VALIDE";
        return new DevisResponse(d.getId(), d.getSejourId(), d.getDestination(), d.getDateDebut(), d.getDateFin(),
                d.getVoyageurs(), d.getNombreChambres(), d.getMontantHotel(), d.getMontantVol(), d.getMontantTotal(),
                DEVISE, statut, d.getCreeLe(), d.getExpireLe(), chambreIdSuggeree, volIdSuggere);
    }
}
