package com.demo.catalog;

import com.demo.catalog.entity.Devis;
import com.demo.catalog.entity.Sejour;
import com.demo.catalog.repository.DevisRepository;
import com.demo.catalog.repository.SejourRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class DevisIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private SejourRepository sejours;

    @Autowired
    private DevisRepository devis;

    private Long sejourId;
    private Long sejourIndisponibleId;

    @BeforeEach
    void setUp() {
        devis.deleteAll();
        sejours.deleteAll();
        sejourId = sejours.save(new Sejour(null, "SEJ-DEVIS-01", "Atar",
                "Sejour devis", new BigDecimal("80.00"), new BigDecimal("450.00"),
                1, 4, LocalDate.of(2026, 1, 1), LocalDate.of(2027, 12, 31), true)).getId();
        sejourIndisponibleId = sejours.save(new Sejour(null, "SEJ-DEVIS-02", "Atar",
                "Sejour complet", new BigDecimal("80.00"), new BigDecimal("450.00"),
                1, 4, LocalDate.of(2026, 1, 1), LocalDate.of(2027, 12, 31), false)).getId();
    }

    @Test
    void devis_succes_calculeLesMontantsEtPersiste() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/sejours/" + sejourId + "/devis")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dateDebut\":\"2027-05-01\",\"dateFin\":\"2027-05-04\","
                                + "\"voyageurs\":2,\"nombreChambres\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.sejourId", is(sejourId.intValue())))
                .andExpect(jsonPath("$.montantHotel", is(240.00)))
                .andExpect(jsonPath("$.montantVol", is(900.00)))
                .andExpect(jsonPath("$.montantTotal", is(1140.00)))
                .andExpect(jsonPath("$.devise", is("EUR")))
                .andExpect(jsonPath("$.statut", is("VALIDE")))
                .andExpect(jsonPath("$.chambreIdSuggeree", is(7)))
                .andExpect(jsonPath("$.volIdSuggere", is(5)))
                .andReturn();

        String devisId = new com.fasterxml.jackson.databind.ObjectMapper()
                .readTree(result.getResponse().getContentAsString()).get("id").asText();
        mockMvc.perform(get("/api/devis/" + devisId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.montantTotal", is(1140.00)));
    }

    @Test
    void devis_plusieursChambres_multiplieLeMontantHotel() throws Exception {
        mockMvc.perform(post("/api/sejours/" + sejourId + "/devis")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dateDebut\":\"2027-05-01\",\"dateFin\":\"2027-05-04\","
                                + "\"voyageurs\":2,\"nombreChambres\":2}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.montantHotel", is(480.00)))
                .andExpect(jsonPath("$.montantTotal", is(1380.00)));
    }

    @Test
    void devis_datesIncoherentes_reponse422() throws Exception {
        mockMvc.perform(post("/api/sejours/" + sejourId + "/devis")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dateDebut\":\"2027-05-04\",\"dateFin\":\"2027-05-04\",\"voyageurs\":2}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.title", is("Business rule rejected")))
                .andExpect(jsonPath("$.detail", is("dateFin doit etre posterieure a dateDebut")));
    }

    @Test
    void devis_datePassee_reponse422() throws Exception {
        mockMvc.perform(post("/api/sejours/" + sejourId + "/devis")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dateDebut\":\"2020-01-01\",\"dateFin\":\"2020-01-03\",\"voyageurs\":2}"))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void devis_datesHorsFenetre_reponse422() throws Exception {
        mockMvc.perform(post("/api/sejours/" + sejourId + "/devis")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dateDebut\":\"2028-01-01\",\"dateFin\":\"2028-01-03\",\"voyageurs\":2}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail", is("Dates hors de la fenetre de disponibilite du sejour")));
    }

    @Test
    void devis_voyageursHorsCapacite_reponse422() throws Exception {
        mockMvc.perform(post("/api/sejours/" + sejourId + "/devis")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dateDebut\":\"2027-05-01\",\"dateFin\":\"2027-05-04\",\"voyageurs\":9}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail",
                        is("Nombre de voyageurs incompatible avec la capacite du sejour")));
    }

    @Test
    void devis_sejourIndisponible_reponse422() throws Exception {
        mockMvc.perform(post("/api/sejours/" + sejourIndisponibleId + "/devis")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dateDebut\":\"2027-05-01\",\"dateFin\":\"2027-05-04\",\"voyageurs\":2}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail", is("Sejour non disponible a la reservation")));
    }

    @Test
    void devis_sejourInconnu_reponse404() throws Exception {
        mockMvc.perform(post("/api/sejours/99999/devis")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dateDebut\":\"2027-05-01\",\"dateFin\":\"2027-05-04\",\"voyageurs\":2}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail", is("Sejour 99999 introuvable")));
    }

    @Test
    void devis_corpsInvalide_reponse400AvecDetails() throws Exception {
        mockMvc.perform(post("/api/sejours/" + sejourId + "/devis")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dateDebut\":\"2027-05-01\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title", is("Validation failed")))
                .andExpect(jsonPath("$.details.dateFin").exists())
                .andExpect(jsonPath("$.details.voyageurs").exists());
    }

    @Test
    void devis_consultationInconnue_reponse404() throws Exception {
        mockMvc.perform(get("/api/devis/inconnu"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail", is("Devis inconnu introuvable")));
    }

    @Test
    void devis_expire_afficheStatutExpire() throws Exception {
        Devis expire = new Devis("devis-expire-test", sejourId, "Atar",
                LocalDate.of(2027, 5, 1), LocalDate.of(2027, 5, 4), 2, 1,
                new BigDecimal("240.00"), new BigDecimal("900.00"), new BigDecimal("1140.00"),
                Instant.now().minusSeconds(7200), Instant.now().minusSeconds(3600));
        devis.save(expire);

        mockMvc.perform(get("/api/devis/devis-expire-test"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut", is("EXPIRE")));
    }
}
