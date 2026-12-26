package com.demo.flight;

import com.demo.flight.dto.BlocageRequest;
import com.demo.flight.dto.VolRequest;
import com.demo.flight.repository.BlocageVolRepository;
import com.demo.flight.repository.VolRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "app.provider.hold-ttl-seconds=1")
@AutoConfigureMockMvc
class BlocageExpirationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private VolRepository volRepository;
    @Autowired private BlocageVolRepository blocageRepository;

    @Test
    void expiredHold_shouldBeReleased_andSeatsRestored() throws Exception {
        String body = mockMvc.perform(post("/api/vols").contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new VolRequest("AF-EXP-" + UUID.randomUUID(), 1))))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        Long volId = objectMapper.readTree(body).get("id").asLong();
        String resId = "res-" + UUID.randomUUID();
        mockMvc.perform(post("/api/vol/blocages").header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new BlocageRequest(resId, volId, 1, new BigDecimal("210.00")))))
                .andExpect(status().isCreated());
        assertThat(volRepository.findById(volId).orElseThrow().getNombreSiegesDisponibles()).isZero();

        Thread.sleep(1200);
        mockMvc.perform(get("/api/vol/blocages/VOL-" + resId))
                .andExpect(status().isOk()).andExpect(jsonPath("$.statut").value("EXPIRE"));
        assertThat(volRepository.findById(volId).orElseThrow().getNombreSiegesDisponibles()).isEqualTo(1);
        mockMvc.perform(post("/api/vol/blocages/VOL-" + resId + "/confirmation")
                        .header("Idempotency-Key", UUID.randomUUID().toString()))
                .andExpect(status().isConflict());
        blocageRepository.deleteAll();
        volRepository.deleteAll();
    }
}
