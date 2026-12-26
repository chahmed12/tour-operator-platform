package com.demo.catalog.controller;

import com.demo.catalog.dto.DevisRequest;
import com.demo.catalog.dto.DevisResponse;
import com.demo.catalog.dto.PageResponse;
import com.demo.catalog.dto.SejourResponse;
import com.demo.catalog.service.DevisService;
import com.demo.catalog.service.SejourService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping(path = "/api", produces = MediaType.APPLICATION_JSON_VALUE)
public class SejourController {

    private final SejourService sejourService;
    private final DevisService devisService;

    public SejourController(SejourService sejourService, DevisService devisService) {
        this.sejourService = sejourService;
        this.devisService = devisService;
    }

    @GetMapping("/sejours")
    public PageResponse<SejourResponse> search(
            @RequestParam(required = false) String destination,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateDebut,
            @RequestParam(required = false) Integer voyageurs,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return sejourService.search(destination, dateDebut, voyageurs, page, size);
    }

    @GetMapping("/sejours/{id}")
    public SejourResponse getById(@PathVariable Long id) {
        return sejourService.findById(id);
    }

    @PostMapping("/sejours/{id}/devis")
    public DevisResponse creerDevis(@PathVariable Long id, @Valid @RequestBody DevisRequest request) {
        return devisService.creer(id, request);
    }

    @GetMapping("/devis/{id}")
    public DevisResponse consulterDevis(@PathVariable String id) {
        return devisService.consulter(id);
    }
}
