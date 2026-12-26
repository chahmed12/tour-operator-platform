package com.demo.flight.config;

import com.demo.flight.exception.ProviderExceptions.FournisseurRefusException;
import com.demo.flight.exception.ProviderExceptions.ServiceIndisponibleException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class SimulationGuard {

    private static final Logger log = LoggerFactory.getLogger(SimulationGuard.class);
    private final SimulationState state;

    public SimulationGuard(SimulationState state) { this.state = state; }

    /** V?rifi? avant l'effet m?tier (sauf REPONSE_PERDUE, appliqu? apr?s commit). */
    public void check(String operation) {
        SimulationState.Config cfg = state.get();
        log.info("Simulation mode={} latenceMs={} operation={}", cfg.mode(), cfg.latenceMs(), operation);
        switch (cfg.mode()) {
            case REFUS -> throw new FournisseurRefusException("Fournisseur h?tel a refus? : " + operation);
            case INDISPONIBLE -> throw new ServiceIndisponibleException("Fournisseur h?tel indisponible");
            case LENT -> sleep(cfg.latenceMs());
            default -> { }
        }
    }

    /** Responsabilit? du client : l'effet est committ? mais la r?ponse n'arrive jamais. */
    public void lostResponse(String operation) {
        SimulationState.Config cfg = state.get();
        if (cfg.mode() == SimulationState.Mode.REPONSE_PERDUE) {
            log.warn("Simulation REPONSE_PERDUE operation={} latenceMs={}", operation, cfg.latenceMs());
            sleep(cfg.latenceMs());
        }
    }

    private void sleep(long ms) {
        try { Thread.sleep(Math.max(0, Math.min(ms, 10000))); }
        catch (InterruptedException ex) { Thread.currentThread().interrupt(); }
    }
}
