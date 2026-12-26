package com.demo.hotel.controller;

import com.demo.hotel.dto.BlocageRequest;
import com.demo.hotel.dto.BlocageResponse;
import com.demo.hotel.service.BlocageOrchestrator;
import com.demo.hotel.service.BlocageService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** API fournisseur h?tel : blocage, confirmation, annulation, consultation par r?f?rence. */
@RestController
@RequestMapping("/api/hotel/blocages")
public class BlocageController {

    private final BlocageOrchestrator orchestrator;
    private final BlocageService service;

    public BlocageController(BlocageOrchestrator orchestrator, BlocageService service) {
        this.orchestrator = orchestrator;
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<BlocageResponse> hold(
            @RequestHeader("Idempotency-Key") String key,
            @Valid @RequestBody BlocageRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(orchestrator.hold(key, request));
    }

    @PostMapping("/{reference}/confirmation")
    public BlocageResponse confirm(@RequestHeader("Idempotency-Key") String key,
                                   @PathVariable String reference) {
        return orchestrator.confirm(key, reference);
    }

    @PostMapping("/{reference}/annulation")
    public BlocageResponse cancel(@RequestHeader("Idempotency-Key") String key,
                                  @PathVariable String reference) {
        return orchestrator.cancel(key, reference);
    }

    @GetMapping("/{reference}")
    public BlocageResponse get(@PathVariable String reference) {
        return service.get(reference);
    }

    @GetMapping
    public List<BlocageResponse> byReservation(@RequestParam String reservationId) {
        return service.findByReservation(reservationId);
    }
}
