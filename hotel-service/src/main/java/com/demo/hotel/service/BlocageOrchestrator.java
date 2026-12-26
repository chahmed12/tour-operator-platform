package com.demo.hotel.service;

import com.demo.hotel.common.IdempotencyHelper;
import com.demo.hotel.config.SimulationGuard;
import com.demo.hotel.dto.BlocageRequest;
import com.demo.hotel.dto.BlocageResponse;
import org.springframework.stereotype.Service;

/** Idempotence persist?e + simulation ? r?ponse perdue ? autour des op?rations m?tier. */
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
        String scope = "hold";
        String hash = idem.hash(request);
        String cached = idem.claim(scope, key, hash);
        if (cached != null) {
            return idem.fromJson(cached, BlocageResponse.class);
        }
        try {
            BlocageResponse response = service.hold(request);
            idem.complete(scope, key, idem.toJson(response));
            simulation.lostResponse("hold");
            return response;
        } catch (RuntimeException ex) {
            idem.release(scope, key);
            throw ex;
        }
    }

    public BlocageResponse confirm(String key, String reference) {
        String scope = "confirm:" + reference;
        String hash = idem.hash(reference);
        String cached = idem.claim(scope, key, hash);
        if (cached != null) {
            return idem.fromJson(cached, BlocageResponse.class);
        }
        try {
            BlocageResponse response = service.confirm(reference);
            idem.complete(scope, key, idem.toJson(response));
            simulation.lostResponse("confirm");
            return response;
        } catch (RuntimeException ex) {
            idem.release(scope, key);
            throw ex;
        }
    }

    public BlocageResponse cancel(String key, String reference) {
        String scope = "cancel:" + reference;
        String hash = idem.hash(reference);
        String cached = idem.claim(scope, key, hash);
        if (cached != null) {
            return idem.fromJson(cached, BlocageResponse.class);
        }
        try {
            BlocageResponse response = service.cancel(reference);
            idem.complete(scope, key, idem.toJson(response));
            simulation.lostResponse("cancel");
            return response;
        } catch (RuntimeException ex) {
            idem.release(scope, key);
            throw ex;
        }
    }
}
