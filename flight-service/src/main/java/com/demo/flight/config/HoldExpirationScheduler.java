package com.demo.flight.config;

import com.demo.flight.service.BlocageService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@EnableScheduling
@ConditionalOnProperty(name = "app.provider.expiration-enabled", havingValue = "true", matchIfMissing = true)
public class HoldExpirationScheduler {

    private static final Logger log = LoggerFactory.getLogger(HoldExpirationScheduler.class);
    private final BlocageService service;

    public HoldExpirationScheduler(BlocageService service) { this.service = service; }

    @Scheduled(fixedDelayString = "${app.provider.expiration-scan-ms:5000}")
    public void sweep() {
        int expired = service.expireOutdatedHolds();
        if (expired > 0) {
            log.info("Blocages h?tel expir?s={} stock restitu?", expired);
        }
    }
}
