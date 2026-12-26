package com.demo.payment.service;

import com.demo.payment.common.IdempotencyHelper;
import com.demo.payment.config.SimulationGuard;
import com.demo.payment.dto.AutorisationRequest;
import com.demo.payment.dto.AutorisationResponse;
import org.springframework.stereotype.Service;

import java.util.function.Supplier;

@Service
public class AutorisationOrchestrator {

    private final AutorisationService service;
    private final IdempotencyHelper idem;
    private final SimulationGuard simulation;

    public AutorisationOrchestrator(AutorisationService service, IdempotencyHelper idem, SimulationGuard simulation) {
        this.service = service;
        this.idem = idem;
        this.simulation = simulation;
    }

    public AutorisationResponse authorize(String key, AutorisationRequest req) {
        return run("authorize", key, idem.hash(req), () -> service.authorize(req));
    }

    public AutorisationResponse capture(String key, String ref) {
        return run("capture:" + ref, key, idem.hash(ref), () -> service.capture(ref));
    }

    public AutorisationResponse cancel(String key, String ref) {
        return run("cancel:" + ref, key, idem.hash(ref), () -> service.cancel(ref));
    }

    public AutorisationResponse refund(String key, String ref) {
        return run("refund:" + ref, key, idem.hash(ref), () -> service.refund(ref));
    }

    private AutorisationResponse run(String scope, String key, String hash,
                                     Supplier<AutorisationResponse> op) {
        String cached = idem.claim(scope, key, hash);
        if (cached != null) return idem.fromJson(cached, AutorisationResponse.class);
        try {
            AutorisationResponse response = op.get();
            idem.complete(scope, key, idem.toJson(response));
            simulation.lostResponse(scope);
            return response;
        } catch (RuntimeException ex) {
            idem.release(scope, key);
            throw ex;
        }
    }
}
