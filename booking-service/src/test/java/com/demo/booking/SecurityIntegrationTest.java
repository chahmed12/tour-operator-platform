package com.demo.booking;

import com.demo.booking.entity.Reservation;
import com.demo.booking.entity.ReservationStatut;
import com.demo.booking.repository.ReservationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class SecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ReservationRepository reservations;

    private String reservationClient1;

    private static String basic(String credentials) {
        return "Basic " + java.util.Base64.getEncoder().encodeToString(credentials.getBytes());
    }

    @BeforeEach
    void setUp() {
        reservations.deleteAllInBatch();
        Reservation r = new Reservation();
        reservationClient1 = UUID.randomUUID().toString();
        r.setId(reservationClient1);
        r.setClientId("client-1");
        r.setDestination("Dakar");
        r.setDateDebut(LocalDate.of(2027, 3, 1));
        r.setDateFin(LocalDate.of(2027, 3, 8));
        r.setVoyageurs(2);
        r.setNombreChambres(1);
        r.setCompteNumero("C-1");
        r.setMontantHotel(BigDecimal.valueOf(400));
        r.setMontantVol(BigDecimal.valueOf(600));
        r.setMontantTotal(BigDecimal.valueOf(1000));
        r.setStatut(ReservationStatut.PENDING);
        r.setCreatedAt(Instant.now());
        reservations.saveAndFlush(r);
    }

    @Test
    void sansAuthentification_reponse401ProblemDetail() throws Exception {
        mockMvc.perform(get("/api/reservations/" + reservationClient1))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.title").value("Unauthorized"))
                .andExpect(jsonPath("$.correlationId").exists());
    }

    @Test
    void mauvaisMotDePasse_reponse401() throws Exception {
        mockMvc.perform(get("/api/reservations/" + reservationClient1)
                        .header("Authorization", basic("client-1:mauvais")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void clientNeVoitPasLesReservationsDAutrui() throws Exception {
        mockMvc.perform(get("/api/reservations/" + reservationClient1)
                        .header("Authorization", basic("client-2:client2-dev")))
                .andExpect(status().isNotFound());
        mockMvc.perform(patch("/api/reservations/" + reservationClient1)
                        .header("Authorization", basic("client-2:client2-dev"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"voyageurs\":3}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void proprietaireAccedeASaReservation() throws Exception {
        mockMvc.perform(get("/api/reservations/" + reservationClient1)
                        .header("Authorization", basic("client-1:client-dev")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(reservationClient1))
                .andExpect(jsonPath("$.clientId").value("client-1"));
    }

    @Test
    void reservationCreeeEstRattacheeAuClientAuthentifie() throws Exception {
        String id = UUID.randomUUID().toString();
        mockMvc.perform(post("/api/reservations")
                        .header("Authorization", basic("client-2:client2-dev"))
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"" + id + "\",\"destination\":\"Dakar\","
                                + "\"dateDebut\":\"2027-03-01\",\"dateFin\":\"2027-03-08\",\"voyageurs\":2,"
                                + "\"chambreId\":1,\"volId\":2,\"nombreChambres\":1,\"compteNumero\":\"C-1\","
                                + "\"montantHotel\":400.00,\"montantVol\":600.00}"))
                .andExpect(status().isAccepted());
        mockMvc.perform(get("/api/reservations/" + id)
                        .header("Authorization", basic("client-2:client2-dev")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.clientId").value("client-2"));
        mockMvc.perform(get("/api/reservations/" + id)
                        .header("Authorization", basic("client-1:client-dev")))
                .andExpect(status().isNotFound());
    }
}
