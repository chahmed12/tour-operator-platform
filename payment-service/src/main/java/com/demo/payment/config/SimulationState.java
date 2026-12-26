package com.demo.payment.config;

import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicReference;

/**
 * Etat de simulation des pannes du fournisseur h?telier (activable via /api/admin/simulation en profil demo).
 */
@Component
public class SimulationState {

    public enum Mode { NORMAL, REFUS, LENT, INDISPONIBLE, REPONSE_PERDUE }

    public record Config(Mode mode, long latenceMs) {}

    private final AtomicReference<Config> current = new AtomicReference<>(new Config(Mode.NORMAL, 3000));

    public Config get() {
        return current.get();
    }

    public void set(Config config) {
        current.set(config);
    }

    public void reset() {
        current.set(new Config(Mode.NORMAL, 3000));
    }
}
