package com.demo.payment.controller;

import com.demo.payment.dto.AutorisationRequest;
import com.demo.payment.dto.AutorisationResponse;
import com.demo.payment.service.AutorisationOrchestrator;
import com.demo.payment.service.AutorisationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/paiements/autorisations")
public class AutorisationController {

    private final AutorisationOrchestrator orchestrator;
    private final AutorisationService service;

    public AutorisationController(AutorisationOrchestrator orchestrator, AutorisationService service) {
        this.orchestrator = orchestrator;
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<AutorisationResponse> authorize(@RequestHeader("Idempotency-Key") String key,
                                                          @Valid @RequestBody AutorisationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(orchestrator.authorize(key, request));
    }

    @PostMapping("/{reference}/capture")
    public AutorisationResponse capture(@RequestHeader("Idempotency-Key") String key,
                                        @PathVariable String reference) {
        return orchestrator.capture(key, reference);
    }

    @PostMapping("/{reference}/annulation")
    public AutorisationResponse cancel(@RequestHeader("Idempotency-Key") String key,
                                       @PathVariable String reference) {
        return orchestrator.cancel(key, reference);
    }

    @PostMapping("/{reference}/remboursement")
    public AutorisationResponse refund(@RequestHeader("Idempotency-Key") String key,
                                       @PathVariable String reference) {
        return orchestrator.refund(key, reference);
    }

    @GetMapping("/{reference}")
    public AutorisationResponse get(@PathVariable String reference) {
        return service.get(reference);
    }
}
