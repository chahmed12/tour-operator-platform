package com.demo.hotel;

import com.demo.hotel.dto.BlocageRequest;
import com.demo.hotel.dto.ChambreRequest;
import com.demo.hotel.entity.BlocageHotel;
import com.demo.hotel.repository.BlocageHotelRepository;
import com.demo.hotel.repository.ChambreRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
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
    @Autowired private ChambreRepository chambreRepository;
    @Autowired private BlocageHotelRepository blocageRepository;

    @Test
    void expiredHold_shouldBeReleased_andStockRestored() throws Exception {
        String body = mockMvc.perform(post("/api/chambres").contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ChambreRequest("Double", 2, 1))))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        Long chambreId = objectMapper.readTree(body).get("id").asLong();
        String resId = "res-" + UUID.randomUUID();
        BlocageRequest req = new BlocageRequest(resId, chambreId, 1,
                LocalDate.of(2027, 6, 1), LocalDate.of(2027, 6, 8), 2, new BigDecimal("480.00"));

        mockMvc.perform(post("/api/hotel/blocages").header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated());
        assertThat(chambreRepository.findById(chambreId).orElseThrow().getNombreDisponible()).isZero();

        Thread.sleep(1200);
        mockMvc.perform(get("/api/hotel/blocages/HOT-" + resId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("EXPIRE"));
        assertThat(chambreRepository.findById(chambreId).orElseThrow().getNombreDisponible()).isEqualTo(1);

        mockMvc.perform(post("/api/hotel/blocages/HOT-" + resId + "/confirmation")
                        .header("Idempotency-Key", UUID.randomUUID().toString()))
                .andExpect(status().isConflict());

        blocageRepository.deleteAll();
        chambreRepository.deleteAll();
    }
}
