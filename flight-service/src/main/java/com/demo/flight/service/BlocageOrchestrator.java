package com.demo.flight.service;

import com.demo.flight.common.IdempotencyHelper;
import com.demo.flight.config.SimulationGuard;
import com.demo.flight.dto.BlocageRequest;
import com.demo.flight.dto.BlocageResponse;
import org.springframework.stereotype.Service;

@Service
public class BlocageOrchestrator {

    private final BlocageService service;
    private final IdempotencyHelper idem;
    private final SimulationGuard simulation;

    public BlocageOrchestrator(BlocageService service, IdempotencyHelper idem, SimulationGuard simulation) {
        this.service = service;
        this.idem = idem;
        this.simulation = simulation;
    }

    public BlocageResponse hold(String key, BlocageRequest request) {
        return run("hold", key, idem.hash(request), () -> service.hold(request));
    }

    public BlocageResponse confirm(String key, String reference) {
        return run("confirm:" + reference, key, idem.hash(reference), () -> service.confirm(reference));
    }

    public BlocageResponse cancel(String key, String reference) {
        return run("cancel:" + reference, key, idem.hash(reference), () -> service.cancel(reference));
    }

    private BlocageResponse run(String scope, String key, String hash, java.util.function.Supplier<BlocageResponse> op) {
        String cached = idem.claim(scope, key, hash);
        if (cached != null) return idem.fromJson(cached, BlocageResponse.class);
        try {
            BlocageResponse response = op.get();
            idem.complete(scope, key, idem.toJson(response));
            simulation.lostResponse(scope);
            return response;
        } catch (RuntimeException ex) {
            idem.release(scope, key);
            throw ex;
        }
    }
}
