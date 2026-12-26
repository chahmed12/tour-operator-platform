package com.demo.catalog.service;

import com.demo.catalog.dto.PageResponse;
import com.demo.catalog.dto.SejourResponse;
import com.demo.catalog.entity.Sejour;
import com.demo.catalog.exception.CatalogExceptions.ResourceNotFoundException;
import com.demo.catalog.repository.SejourRepository;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Service
public class SejourService {

    private static final int MAX_PAGE_SIZE = 100;

    private final SejourRepository sejours;

    public SejourService(SejourRepository sejours) {
        this.sejours = sejours;
    }

    @Transactional(readOnly = true)
    public PageResponse<SejourResponse> search(String destination, LocalDate dateDebut, Integer voyageurs,
                                               int page, int size) {
        if (page < 0) throw new IllegalArgumentException("page doit etre positif ou nul");
        if (size < 1 || size > MAX_PAGE_SIZE) throw new IllegalArgumentException("size doit etre entre 1 et " + MAX_PAGE_SIZE);

        Specification<Sejour> spec = filters(destination, dateDebut, voyageurs);
        Pageable pageable = PageRequest.of(page, size, Sort.by("destination").ascending().and(Sort.by("id")));
        Page<SejourResponse> result = sejours.findAll(spec, pageable).map(SejourResponse::from);
        return PageResponse.of(result);
    }

    @Transactional(readOnly = true)
    public SejourResponse findById(Long id) {
        return sejours.findById(id).map(SejourResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("Sejour " + id + " introuvable"));
    }

    /**
     * Filtres combinables :
     * - destination : correspondance partielle, insensible a la casse ;
     * - dateDebut : le sejour doit couvrir la date de depart souhaitee ;
     * - voyageurs : la capacite du sejour doit accepter ce nombre de voyageurs.
     */
    private Specification<Sejour> filters(String destination, LocalDate dateDebut, Integer voyageurs) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (destination != null && !destination.isBlank()) {
                predicates.add(cb.like(cb.lower(root.get("destination")),
                        "%" + destination.toLowerCase() + "%"));
            }
            if (dateDebut != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("dateDebutDispo"), dateDebut));
                predicates.add(cb.greaterThanOrEqualTo(root.get("dateFinDispo"), dateDebut));
            }
            if (voyageurs != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("capaciteMin"), voyageurs));
                predicates.add(cb.greaterThanOrEqualTo(root.get("capaciteMax"), voyageurs));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
