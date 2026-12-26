package com.demo.payment.controller;

import com.demo.payment.config.SimulationState;
import com.demo.payment.dto.SimulationRequest;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Simulation de pannes fournisseur, uniquement dans le profil demo. */
@RestController
@Profile("demo")
@RequestMapping("/api/admin/simulation")
public class SimulationController {

    private final SimulationState state;

    public SimulationController(SimulationState state) { this.state = state; }

    @PostMapping
    public SimulationState.Config set(@RequestBody SimulationRequest request) {
        SimulationState.Config config = new SimulationState.Config(
                request.getMode(), request.getLatenceMs() == null ? 3000 : request.getLatenceMs());
        state.set(config);
        return config;
    }

    @PostMapping("/reset")
    public ResponseEntity<SimulationState.Config> reset() {
        state.reset();
        return ResponseEntity.ok(state.get());
    }
}
