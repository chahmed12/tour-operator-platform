package com.demo.catalog;

import com.demo.catalog.entity.Sejour;
import com.demo.catalog.repository.DevisRepository;
import com.demo.catalog.repository.SejourRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class SejourSearchIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private SejourRepository sejours;

    @Autowired
    private DevisRepository devis;

    private Long sejourPrintemps;

    @BeforeEach
    void setUp() {
        devis.deleteAll();
        sejours.deleteAll();
        sejourPrintemps = sejours.save(new Sejour(null, "SEJ-TEST-01", "Nouakchott",
                "Sejour test capitale", new BigDecimal("65.00"), new BigDecimal("380.00"),
                1, 4, LocalDate.of(2026, 3, 1), LocalDate.of(2026, 6, 30), true)).getId();
        sejours.save(new Sejour(null, "SEJ-TEST-02", "Atar",
                "Sejour test desert", new BigDecimal("75.00"), new BigDecimal("420.00"),
                1, 6, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31), true));
        sejours.save(new Sejour(null, "SEJ-TEST-03", "Chinguetti",
                "Sejour test cite ancienne", new BigDecimal("85.00"), new BigDecimal("450.00"),
                2, 4, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31), true));
    }

    @Test
    void search_sansFiltre_retourneTousLesSejoursTrieesParDestination() throws Exception {
        mockMvc.perform(get("/api/sejours"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(3)))
                .andExpect(jsonPath("$.content", hasSize(3)))
                .andExpect(jsonPath("$.content[0].destination", is("Atar")))
                .andExpect(jsonPath("$.content[1].destination", is("Chinguetti")))
                .andExpect(jsonPath("$.content[2].destination", is("Nouakchott")));
    }

    @Test
    void search_parDestination_insensibleALaCasse() throws Exception {
        mockMvc.perform(get("/api/sejours").param("destination", "CHINGUETTI"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(1)))
                .andExpect(jsonPath("$.content[0].code", is("SEJ-TEST-03")));
    }

    @Test
    void search_parDateDebut_retientLesSejoursCouvrantLaDate() throws Exception {
        mockMvc.perform(get("/api/sejours").param("dateDebut", "2026-04-01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(3)));
        mockMvc.perform(get("/api/sejours").param("dateDebut", "2026-07-01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(2)))
                .andExpect(jsonPath("$.content[0].destination", is("Atar")))
                .andExpect(jsonPath("$.content[1].destination", is("Chinguetti")));
    }

    @Test
    void search_parVoyageurs_filtreSurLaCapacite() throws Exception {
        mockMvc.perform(get("/api/sejours").param("voyageurs", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(2)));
        mockMvc.perform(get("/api/sejours").param("voyageurs", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(3)));
        mockMvc.perform(get("/api/sejours").param("voyageurs", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(1)))
                .andExpect(jsonPath("$.content[0].destination", is("Atar")));
    }

    @Test
    void search_pagination_respectePageEtTaille() throws Exception {
        mockMvc.perform(get("/api/sejours").param("page", "0").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.totalElements", is(3)))
                .andExpect(jsonPath("$.totalPages", is(2)))
                .andExpect(jsonPath("$.hasNext", is(true)));
        mockMvc.perform(get("/api/sejours").param("page", "1").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.hasNext", is(false)));
    }

    @Test
    void search_tailleInvalide_reponse400ProblemDetail() throws Exception {
        mockMvc.perform(get("/api/sejours").param("size", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title", is("Bad request")))
                .andExpect(jsonPath("$.detail", is("La requete est invalide")));
    }

    @Test
    void search_dateInvalide_reponse400() throws Exception {
        mockMvc.perform(get("/api/sejours").param("dateDebut", "pas-une-date"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getById_sejourConnu_retourneLeDetail() throws Exception {
        mockMvc.perform(get("/api/sejours/" + sejourPrintemps))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code", is("SEJ-TEST-01")))
                .andExpect(jsonPath("$.destination", is("Nouakchott")))
                .andExpect(jsonPath("$.capaciteMin", is(1)))
                .andExpect(jsonPath("$.capaciteMax", is(4)));
    }

    @Test
    void getById_sejourInconnu_reponse404ProblemDetail() throws Exception {
        mockMvc.perform(get("/api/sejours/99999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title", is("Resource not found")))
                .andExpect(jsonPath("$.detail", is("Sejour 99999 introuvable")))
                .andExpect(jsonPath("$.correlationId").exists());
    }
}
