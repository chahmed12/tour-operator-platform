package com.demo.hotel;

import com.demo.hotel.dto.BlocageRequest;
import com.demo.hotel.dto.ChambreRequest;
import com.demo.hotel.entity.BlocageHotel;
import com.demo.hotel.repository.BlocageHotelRepository;
import com.demo.hotel.repository.ChambreRepository;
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
import java.time.LocalDate;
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
class BlocageIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private ChambreRepository chambreRepository;
    @Autowired private BlocageHotelRepository blocageRepository;

    @AfterEach
    void cleanup() {
        blocageRepository.deleteAll();
        chambreRepository.deleteAll();
    }

    private Long createChambre(int stock) throws Exception {
        String body = mockMvc.perform(post("/api/chambres").contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ChambreRequest("Double", 2, stock))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asLong();
    }

    private BlocageRequest blocage(Long chambreId, int n) {
        return new BlocageRequest("res-" + UUID.randomUUID(), chambreId, n,
                LocalDate.of(2027, 6, 1), LocalDate.of(2027, 6, 8), 2, new BigDecimal("480.00"));
    }

    private void setMode(String mode, long latenceMs) throws Exception {
        mockMvc.perform(post("/api/admin/simulation").contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("mode", mode, "latenceMs", latenceMs))))
                .andExpect(status().isOk());
    }

    @Test
    void hold_confirm_and_get_shouldWork_andDecrementStock() throws Exception {
        Long chambreId = createChambre(3);
        BlocageRequest req = blocage(chambreId, 2);
        String key = UUID.randomUUID().toString();

        mockMvc.perform(post("/api/hotel/blocages").header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.statut").value("BLOQUE"))
                .andExpect(jsonPath("$.reference").value("HOT-" + req.getReservationId()));

        assertThat(chambreRepository.findById(chambreId).orElseThrow().getNombreDisponible()).isEqualTo(1);

        mockMvc.perform(post("/api/hotel/blocages/HOT-" + req.getReservationId() + "/confirmation")
                        .header("Idempotency-Key", UUID.randomUUID().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("CONFIRME"));

        mockMvc.perform(get("/api/hotel/blocages/HOT-" + req.getReservationId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("CONFIRME"));
    }

    @Test
    void cancel_shouldRestoreStock() throws Exception {
        Long chambreId = createChambre(1);
        BlocageRequest req = blocage(chambreId, 1);
        mockMvc.perform(post("/api/hotel/blocages").header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated());
        assertThat(chambreRepository.findById(chambreId).orElseThrow().getNombreDisponible()).isZero();

        mockMvc.perform(post("/api/hotel/blocages/HOT-" + req.getReservationId() + "/annulation")
                        .header("Idempotency-Key", UUID.randomUUID().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("ANNULE"));
        assertThat(chambreRepository.findById(chambreId).orElseThrow().getNombreDisponible()).isEqualTo(1);
    }

    @Test
    void concurrentHolds_shouldNeverOversell() throws Exception {
        Long chambreId = createChambre(2);
        ExecutorService pool = Executors.newFixedThreadPool(6);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> futures = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            BlocageRequest req = blocage(chambreId, 1);
            String json = objectMapper.writeValueAsString(req);
            futures.add(pool.submit(() -> {
                start.await();
                return mockMvc.perform(post("/api/hotel/blocages")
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
        assertThat(chambreRepository.findById(chambreId).orElseThrow().getNombreDisponible()).isZero();
    }

    @Test
    void idempotency_sameKeySameBody_returnsSameResult_andDifferentBodyReturns422() throws Exception {
        Long chambreId = createChambre(5);
        BlocageRequest req = blocage(chambreId, 1);
        String key = UUID.randomUUID().toString();
        String json = objectMapper.writeValueAsString(req);

        String first = mockMvc.perform(post("/api/hotel/blocages").header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String second = mockMvc.perform(post("/api/hotel/blocages").header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        assertThat(second).isEqualTo(first);

        BlocageRequest other = blocage(chambreId, 2);
        mockMvc.perform(post("/api/hotel/blocages").header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(other)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.status").value(422));
    }

    @Test
    void idempotency_concurrentSameKey_returns409() throws Exception {
        setMode("LENT", 400);
        Long chambreId = createChambre(5);
        BlocageRequest req = blocage(chambreId, 1);
        String json = objectMapper.writeValueAsString(req);
        String key = UUID.randomUUID().toString();
        ExecutorService pool = Executors.newFixedThreadPool(2);
        Future<Integer> f1 = pool.submit(() -> mockMvc.perform(post("/api/hotel/blocages")
                        .header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andReturn().getResponse().getStatus());
        Thread.sleep(150); // la premiere requete a reserve la cle et est en cours (mode LENT)
        Future<Integer> f2 = pool.submit(() -> mockMvc.perform(post("/api/hotel/blocages")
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
        Long chambreId = createChambre(5);
        BlocageRequest req = blocage(chambreId, 1);
        String json = objectMapper.writeValueAsString(req);

        setMode("REFUS", 0);
        mockMvc.perform(post("/api/hotel/blocages").header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.status").value(422))
                .andExpect(jsonPath("$.correlationId").exists());

        setMode("INDISPONIBLE", 0);
        mockMvc.perform(post("/api/hotel/blocages").header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value(503));
        setMode("NORMAL", 0);
    }

    @Test
    void missingIdempotencyKey_shouldReturn400() throws Exception {
        Long chambreId = createChambre(5);
        mockMvc.perform(post("/api/hotel/blocages").contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(blocage(chambreId, 1))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }
}
