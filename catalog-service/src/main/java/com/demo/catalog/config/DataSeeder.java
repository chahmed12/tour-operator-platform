package com.demo.catalog.config;

import com.demo.catalog.entity.Sejour;
import com.demo.catalog.repository.SejourRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Jeu de donnees de demonstration, insere une seule fois si la base est vide.
 * Desactivable via app.catalog.seed-enabled=false.
 */
@Component
public class DataSeeder implements ApplicationRunner {

    private final SejourRepository sejours;
    private final boolean seedEnabled;

    public DataSeeder(SejourRepository sejours,
                      @Value("${app.catalog.seed-enabled:false}") boolean seedEnabled) {
        this.sejours = sejours;
        this.seedEnabled = seedEnabled;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!seedEnabled || sejours.count() > 0) {
            return;
        }
        LocalDate debut = LocalDate.of(2026, 1, 1);
        LocalDate fin = LocalDate.of(2027, 12, 31);
        sejours.save(new Sejour(null, "SEJ-NKC-01", "Nouakchott",
                "Capitale au bord de l'ocean Atlantique, marches et musee national.",
                new BigDecimal("65.00"), new BigDecimal("380.00"), 1, 4, debut, fin, true));
        sejours.save(new Sejour(null, "SEJ-ATAR-02", "Atar",
                "Porte du desert Adrar, oasis et pistes du Sahel.",
                new BigDecimal("75.00"), new BigDecimal("420.00"), 1, 6, debut, fin, true));
        sejours.save(new Sejour(null, "SEJ-CHG-03", "Chinguetti",
                "Cite ancienne bibliotheques et dunes, patrimoine de l'humanite.",
                new BigDecimal("85.00"), new BigDecimal("450.00"), 2, 4, debut, fin, true));
        sejours.save(new Sejour(null, "SEJ-NDB-04", "Nouadhibou",
                "Baie du Levrier, peche et parc du Banc d'Arguin tout proche.",
                new BigDecimal("70.00"), new BigDecimal("400.00"), 1, 3, debut, fin, true));
        sejours.save(new Sejour(null, "SEJ-PNBA-05", "Parc du Banc d'Arguin",
                "Sejour nature entre lagunes, oiseaux migrateurs et villages de pecheurs.",
                new BigDecimal("95.00"), new BigDecimal("480.00"), 2, 8, debut, fin, true));
    }
}
