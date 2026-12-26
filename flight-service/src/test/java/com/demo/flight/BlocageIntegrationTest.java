package com.demo.flight;

import com.demo.flight.dto.BlocageRequest;
import com.demo.flight.dto.VolRequest;
import com.demo.flight.entity.BlocageVol;
import com.demo.flight.repository.BlocageVolRepository;
import com.demo.flight.repository.VolRepository;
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
class BlocageIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private VolRepository volRepository;
    @Autowired private BlocageVolRepository blocageRepository;

    @AfterEach
    void cleanup() {
        blocageRepository.deleteAll();
        volRepository.deleteAll();
    }

    private Long createVol(int seats) throws Exception {
        String body = mockMvc.perform(post("/api/vols").contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new VolRequest("AF-" + UUID.randomUUID(), seats))))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asLong();
    }

    private BlocageRequest blocage(Long volId, int seats) {
        return new BlocageRequest("res-" + UUID.randomUUID(), volId, seats, new BigDecimal("210.00"));
    }

    private void setMode(String mode, long latenceMs) throws Exception {
        mockMvc.perform(post("/api/admin/simulation").contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("mode", mode, "latenceMs", latenceMs))))
                .andExpect(status().isOk());
    }

    @Test
    void hold_confirm_and_get_shouldWork_andDecrementSeats() throws Exception {
        Long volId = createVol(100);
        BlocageRequest req = blocage(volId, 2);
        mockMvc.perform(post("/api/vol/blocages").header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.statut").value("BLOQUE"))
                .andExpect(jsonPath("$.reference").value("VOL-" + req.getReservationId()));
        assertThat(volRepository.findById(volId).orElseThrow().getNombreSiegesDisponibles()).isEqualTo(98);

        mockMvc.perform(post("/api/vol/blocages/VOL-" + req.getReservationId() + "/confirmation")
                        .header("Idempotency-Key", UUID.randomUUID().toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.statut").value("CONFIRME"));
        mockMvc.perform(get("/api/vol/blocages/VOL-" + req.getReservationId()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.statut").value("CONFIRME"));
    }

    @Test
    void cancel_shouldRestoreSeats() throws Exception {
        Long volId = createVol(1);
        BlocageRequest req = blocage(volId, 1);
        mockMvc.perform(post("/api/vol/blocages").header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated());
        assertThat(volRepository.findById(volId).orElseThrow().getNombreSiegesDisponibles()).isZero();

        mockMvc.perform(post("/api/vol/blocages/VOL-" + req.getReservationId() + "/annulation")
                        .header("Idempotency-Key", UUID.randomUUID().toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.statut").value("ANNULE"));
        assertThat(volRepository.findById(volId).orElseThrow().getNombreSiegesDisponibles()).isEqualTo(1);
    }

    @Test
    void concurrentHolds_shouldNeverOversell() throws Exception {
        Long volId = createVol(2);
        ExecutorService pool = Executors.newFixedThreadPool(6);
        java.util.concurrent.CountDownLatch start = new java.util.concurrent.CountDownLatch(1);
        List<Future<Integer>> futures = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            String json = objectMapper.writeValueAsString(blocage(volId, 1));
            futures.add(pool.submit(() -> {
                start.await();
                return mockMvc.perform(post("/api/vol/blocages")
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
            else assertThat(code).isIn(409, 422);
        }
        pool.shutdown();
        assertThat(created).isEqualTo(2);
        assertThat(volRepository.findById(volId).orElseThrow().getNombreSiegesDisponibles()).isZero();
    }

    @Test
    void idempotency_sameKeySameBody_andMismatch() throws Exception {
        Long volId = createVol(5);
        BlocageRequest req = blocage(volId, 1);
        String key = UUID.randomUUID().toString();
        String json = objectMapper.writeValueAsString(req);
        String first = mockMvc.perform(post("/api/vol/blocages").header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String second = mockMvc.perform(post("/api/vol/blocages").header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        assertThat(second).isEqualTo(first);
        mockMvc.perform(post("/api/vol/blocages").header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(blocage(volId, 2))))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void idempotency_concurrentSameKey_returns409() throws Exception {
        setMode("LENT", 400);
        Long volId = createVol(5);
        String json = objectMapper.writeValueAsString(blocage(volId, 1));
        String key = UUID.randomUUID().toString();
        ExecutorService pool = Executors.newFixedThreadPool(2);
        Future<Integer> f1 = pool.submit(() -> mockMvc.perform(post("/api/vol/blocages")
                        .header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andReturn().getResponse().getStatus());
        Thread.sleep(150);
        Future<Integer> f2 = pool.submit(() -> mockMvc.perform(post("/api/vol/blocages")
                        .header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andReturn().getResponse().getStatus());
        assertThat(f1.get(20, TimeUnit.SECONDS)).isEqualTo(201);
        assertThat(f2.get(20, TimeUnit.SECONDS)).isEqualTo(409);
        pool.shutdown();
        setMode("NORMAL", 0);
    }

    @Test
    void simulation_refusAndIndisponible_returnProblemDetails() throws Exception {
        Long volId = createVol(5);
        String json = objectMapper.writeValueAsString(blocage(volId, 1));
        setMode("REFUS", 0);
        mockMvc.perform(post("/api/vol/blocages").header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.correlationId").exists());
        setMode("INDISPONIBLE", 0);
        mockMvc.perform(post("/api/vol/blocages").header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isServiceUnavailable());
        setMode("NORMAL", 0);
    }

    @Test
    void missingIdempotencyKey_shouldReturn400() throws Exception {
        Long volId = createVol(5);
        mockMvc.perform(post("/api/vol/blocages").contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(blocage(volId, 1))))
                .andExpect(status().isBadRequest());
    }
}
