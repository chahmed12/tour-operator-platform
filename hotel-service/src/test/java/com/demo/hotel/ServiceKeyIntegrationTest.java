package com.demo.hotel;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "app.security.service-key-required=true")
@AutoConfigureMockMvc
class ServiceKeyIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void sansCleDeService_reponse401ProblemDetail() throws Exception {
        mockMvc.perform(get("/api/hotel/blocages/INCONNU"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.title").value("Unauthorized"))
                .andExpect(jsonPath("$.detail").value("Cle de service invalide ou absente"));
    }

    @Test
    void mauvaiseCleDeService_reponse401() throws Exception {
        mockMvc.perform(post("/api/hotel/blocages")
                        .header("X-Service-Key", "mauvaise-cle")
                        .header("Idempotency-Key", "k1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void bonneCleDeService_accesAutorise() throws Exception {
        mockMvc.perform(get("/api/hotel/blocages/INCONNU")
                        .header("X-Service-Key", "test-service-key"))
                .andExpect(status().isNotFound());
    }

    @Test
    void actuatorResteAccessibleSansCle() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk());
    }
}
