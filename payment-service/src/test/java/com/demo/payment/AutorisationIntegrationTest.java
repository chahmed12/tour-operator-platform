package com.demo.payment;

import com.demo.payment.dto.AutorisationRequest;
import com.demo.payment.dto.CompteRequest;
import com.demo.payment.entity.Compte;
import com.demo.payment.repository.AutorisationRepository;
import com.demo.payment.repository.CompteRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("demo")
class AutorisationIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private CompteRepository compteRepository;
    @Autowired private AutorisationRepository autorisationRepository;

    @AfterEach
    void cleanup() {
        autorisationRepository.deleteAll();
        compteRepository.deleteAll();
    }

    private String createCompte(String numero, String solde) throws Exception {
        mockMvc.perform(post("/api/comptes").contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CompteRequest(numero, new BigDecimal(solde)))))
                .andExpect(status().isCreated());
        return numero;
    }

    private AutorisationRequest auth(String compte, String montant) {
        return new AutorisationRequest("res-" + UUID.randomUUID(), compte, new BigDecimal(montant));
    }

    private void setMode(String mode, long latenceMs) throws Exception {
        mockMvc.perform(post("/api/admin/simulation").contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("mode", mode, "latenceMs", latenceMs))))
                .andExpect(status().isOk());
    }

    private BigDecimal solde(String numero) {
        return compteRepository.findByNumero(numero).orElseThrow().getSolde();
    }

    @Test
    void authorize_capture_shouldReserveAndDebitOnce() throws Exception {
        String compte = createCompte("C-1", "1000.00");
        AutorisationRequest req = auth(compte, "300.00");
        mockMvc.perform(post("/api/paiements/autorisations")
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.statut").value("AUTORISE"))
                .andExpect(jsonPath("$.reference").value("AUT-" + req.getReservationId()));
        assertThat(solde(compte)).isEqualByComparingTo("700.00");

        String ref = "AUT-" + req.getReservationId();
        mockMvc.perform(post("/api/paiements/autorisations/" + ref + "/capture")
                        .header("Idempotency-Key", UUID.randomUUID().toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.statut").value("CAPTURE"));
        assertThat(solde(compte)).isEqualByComparingTo("700.00");
        mockMvc.perform(get("/api/paiements/autorisations/" + ref))
                .andExpect(status().isOk()).andExpect(jsonPath("$.statut").value("CAPTURE"));
    }

    @Test
    void cancel_shouldReleaseFunds_andRefund_shouldCreditBack() throws Exception {
        String compte = createCompte("C-2", "500.00");
        AutorisationRequest r1 = auth(compte, "100.00");
        mockMvc.perform(post("/api/paiements/autorisations").header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(r1)))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/paiements/autorisations/AUT-" + r1.getReservationId() + "/annulation")
                        .header("Idempotency-Key", UUID.randomUUID().toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.statut").value("ANNULE"));
        assertThat(solde(compte)).isEqualByComparingTo("500.00");

        AutorisationRequest r2 = auth(compte, "200.00");
        mockMvc.perform(post("/api/paiements/autorisations").header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(r2)))
                .andExpect(status().isCreated());
        String ref = "AUT-" + r2.getReservationId();
        mockMvc.perform(post("/api/paiements/autorisations/" + ref + "/capture")
                        .header("Idempotency-Key", UUID.randomUUID().toString()))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/paiements/autorisations/" + ref + "/remboursement")
                        .header("Idempotency-Key", UUID.randomUUID().toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.statut").value("REMBOURSE"));
        assertThat(solde(compte)).isEqualByComparingTo("500.00");
    }

    @Test
    void insufficientBalance_shouldReturn422_andNeverGoNegative() throws Exception {
        String compte = createCompte("C-3", "50.00");
        mockMvc.perform(post("/api/paiements/autorisations").header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(auth(compte, "100.00"))))
                .andExpect(status().isUnprocessableEntity());
        assertThat(solde(compte)).isEqualByComparingTo("50.00");
    }

    @Test
    void concurrentDebits_shouldNeverOverdraw() throws Exception {
        String compte = createCompte("C-4", "100.00");
        ExecutorService pool = Executors.newFixedThreadPool(6);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> futures = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            String json = objectMapper.writeValueAsString(auth(compte, "30.00"));
            futures.add(pool.submit(() -> {
                start.await();
                return mockMvc.perform(post("/api/paiements/autorisations")
                                .header("Idempotency-Key", UUID.randomUUID().toString())
                                .contentType(MediaType.APPLICATION_JSON).content(json))
                        .andReturn().getResponse().getStatus();
            }));
        }
        start.countDown();
        int created = 0;
        for (Future<Integer> f : futures) {
            int code = f.get(20, TimeUnit.SECONDS);
            if (code == 201) created++;
            else assertThat(code).isEqualTo(422);
        }
        pool.shutdown();
        assertThat(created).isEqualTo(3);
        assertThat(solde(compte)).isEqualByComparingTo("10.00");
    }

    @Test
    void idempotency_sameKeySameBody_andDifferentBody() throws Exception {
        String compte = createCompte("C-5", "1000.00");
        AutorisationRequest req = auth(compte, "50.00");
        String key = UUID.randomUUID().toString();
        String json = objectMapper.writeValueAsString(req);
        String first = mockMvc.perform(post("/api/paiements/autorisations").header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String second = mockMvc.perform(post("/api/paiements/autorisations").header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        assertThat(second).isEqualTo(first);
        assertThat(solde(compte)).isEqualByComparingTo("950.00");
        mockMvc.perform(post("/api/paiements/autorisations").header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(auth(compte, "60.00"))))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void simulation_refusAndIndisponible_returnProblemDetails() throws Exception {
        String compte = createCompte("C-6", "1000.00");
        String json = objectMapper.writeValueAsString(auth(compte, "50.00"));
        setMode("REFUS", 0);
        mockMvc.perform(post("/api/paiements/autorisations").header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.correlationId").exists());
        setMode("INDISPONIBLE", 0);
        mockMvc.perform(post("/api/paiements/autorisations").header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isServiceUnavailable());
        setMode("NORMAL", 0);
    }
}
