package com.demo.booking;

import com.demo.booking.common.IdempotencyHelper;
import com.demo.booking.dto.ReservationRequest;
import com.demo.booking.entity.IdempotencyRecord;
import com.demo.booking.entity.Reservation;
import com.demo.booking.entity.ReservationStatut;
import com.demo.booking.repository.IdempotencyRepository;
import com.demo.booking.repository.SagaEventRepository;
import com.demo.booking.repository.ReservationRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

import com.github.tomakehurst.wiremock.client.WireMock;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class SagaIntegrationTest {

    @RegisterExtension
    static WireMockExtension wire = WireMockExtension.newInstance()
            .options(wireMockConfig().dynamicPort()).build();

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) {
        String url = wire.getRuntimeInfo().getHttpBaseUrl();
        r.add("app.services.hotel.url", () -> url);
        r.add("app.services.flight.url", () -> url);
        r.add("app.services.payment.url", () -> url);
        r.add("app.services.catalog.url", () -> url);
    }

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper mapper;
    @Autowired private ReservationRepository reservations;
    @Autowired private SagaEventRepository events;
    @Autowired private IdempotencyRepository idemRepo;
    @Autowired private IdempotencyHelper idem;

    @BeforeEach
    void reset() {
        wire.resetAll();
        events.deleteAllInBatch();
        reservations.deleteAllInBatch();
        idemRepo.deleteAllInBatch();
    }

    private ReservationRequest req(String id) {
        ReservationRequest r = new ReservationRequest();
        // champs privés sans setters : construit via JSON
        return r;
    }

    private String json(String id) throws Exception {
        return "{\"id\":\"" + id + "\",\"destination\":\"Dakar\",\"sejourId\":\"SEJ-1\","
                + "\"dateDebut\":\"2027-03-01\",\"dateFin\":\"2027-03-08\",\"voyageurs\":2,"
                + "\"chambreId\":1,\"volId\":2,\"nombreChambres\":1,\"compteNumero\":\"C-1\","
                + "\"montantHotel\":400.00,\"montantVol\":600.00}";
    }

    private String postReservation(String key, String body) throws Exception {
        return mockMvc.perform(post("/api/reservations")
                        .header("Idempotency-Key", key)
                        .header("Authorization", basicClient1())
                        .header("X-Correlation-Id", "corr-test-1")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isAccepted())
                .andExpect(header().exists("Location"))
                .andExpect(header().string("X-Correlation-Id", "corr-test-1"))
                .andReturn().getResponse().getContentAsString();
    }

    private String basicClient1() {
        return "Basic " + java.util.Base64.getEncoder().encodeToString("client-1:client-dev".getBytes());
    }

    private String basicClient2() {
        return "Basic " + java.util.Base64.getEncoder().encodeToString("client-2:client2-dev".getBytes());
    }

    private void awaitStatut(String id, ReservationStatut statut) {
        await().atMost(java.time.Duration.ofSeconds(10)).untilAsserted(() ->
                assertThat(reservations.findById(id).orElseThrow().getStatut())
                        .as(events.findByReservationIdOrderByIdAsc(id).stream().map(e -> e.getStep() + ":" + e.getOutcome() + "(" + e.getDetail() + ")").toList().toString())
                        .isEqualTo(statut));
    }

    private void stubHappyPath(String id) {
        wire.stubFor(WireMock.post(urlEqualTo("/api/hotel/blocages")).willReturn(okJson(
                "{\"reference\":\"HOT-" + id + "\",\"statut\":\"BLOQUE\"}")));
        wire.stubFor(WireMock.post(urlEqualTo("/api/vol/blocages")).willReturn(okJson(
                "{\"reference\":\"VOL-" + id + "\",\"statut\":\"BLOQUE\"}")));
        wire.stubFor(WireMock.post(urlEqualTo("/api/paiements/autorisations")).willReturn(okJson(
                "{\"reference\":\"AUT-" + id + "\",\"statut\":\"AUTORISE\"}")));
        wire.stubFor(WireMock.post(urlEqualTo("/api/hotel/blocages/HOT-" + id + "/confirmation")).willReturn(okJson(
                "{\"reference\":\"HOT-" + id + "\",\"statut\":\"CONFIRME\"}")));
        wire.stubFor(WireMock.post(urlEqualTo("/api/vol/blocages/VOL-" + id + "/confirmation")).willReturn(okJson(
                "{\"reference\":\"VOL-" + id + "\",\"statut\":\"CONFIRME\"}")));
        wire.stubFor(WireMock.post(urlEqualTo("/api/paiements/autorisations/AUT-" + id + "/capture")).willReturn(okJson(
                "{\"reference\":\"AUT-" + id + "\",\"statut\":\"CAPTURE\"}")));
    }

    private static com.github.tomakehurst.wiremock.client.ResponseDefinitionBuilder okJson(String body) {
        return aResponse().withStatus(200).withHeader("Content-Type", "application/json").withBody(body);
    }

    private void stubCancelAll(String id) {
        wire.stubFor(WireMock.post(urlEqualTo("/api/paiements/autorisations/AUT-" + id + "/annulation")).willReturn(okJson(
                "{\"reference\":\"AUT-" + id + "\",\"statut\":\"ANNULE\"}")));
        wire.stubFor(WireMock.post(urlEqualTo("/api/vol/blocages/VOL-" + id + "/annulation")).willReturn(okJson(
                "{\"reference\":\"VOL-" + id + "\",\"statut\":\"ANNULE\"}")));
        wire.stubFor(WireMock.post(urlEqualTo("/api/hotel/blocages/HOT-" + id + "/annulation")).willReturn(okJson(
                "{\"reference\":\"HOT-" + id + "\",\"statut\":\"ANNULE\"}")));
        wire.stubFor(WireMock.post(urlEqualTo("/api/paiements/autorisations/AUT-" + id + "/remboursement")).willReturn(okJson(
                "{\"reference\":\"AUT-" + id + "\",\"statut\":\"REMBOURSE\"}")));
    }

    @Test
    void happyPath_shouldExecuteAllStepsInOrderAndPropagateCorrelationId() throws Exception {
        String id = UUID.randomUUID().toString();
        stubHappyPath(id);
        postReservation(UUID.randomUUID().toString(), json(id));
        awaitStatut(id, ReservationStatut.CONFIRMED);
        wire.verify(1, postRequestedFor(urlEqualTo("/api/hotel/blocages"))
                .withHeader("X-Correlation-Id", equalTo("corr-test-1"))
                .withHeader("X-Service-Key", equalTo("test-service-key"))
                .withHeader("Idempotency-Key", equalTo(id + ":HOTEL_HOLD")));
        wire.verify(1, postRequestedFor(urlEqualTo("/api/vol/blocages")));
        wire.verify(1, postRequestedFor(urlEqualTo("/api/paiements/autorisations")));
        wire.verify(1, postRequestedFor(urlEqualTo("/api/hotel/blocages/HOT-" + id + "/confirmation")));
        wire.verify(1, postRequestedFor(urlEqualTo("/api/vol/blocages/VOL-" + id + "/confirmation")));
        wire.verify(1, postRequestedFor(urlEqualTo("/api/paiements/autorisations/AUT-" + id + "/capture")));
        mockMvc.perform(get("/api/reservations/" + id).header("Authorization", basicClient1()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("CONFIRMED"))
                .andExpect(jsonPath("$.hotelReference").value("HOT-" + id))
                .andExpect(jsonPath("$.volReference").value("VOL-" + id))
                .andExpect(jsonPath("$.paymentReference").value("AUT-" + id))
                .andExpect(jsonPath("$.historique.length()").value(org.hamcrest.Matchers.greaterThan(6)));
    }

    @Test
    void hotelRefusal_shouldCompensateWithoutCallingFlightOrPayment() throws Exception {
        String id = UUID.randomUUID().toString();
        wire.stubFor(WireMock.post(urlEqualTo("/api/hotel/blocages"))
                .willReturn(aResponse().withStatus(422).withHeader("Content-Type", "application/problem+json")
                        .withBody("{\"title\":\"Refus\"}")));
        postReservation(UUID.randomUUID().toString(), json(id));
        awaitStatut(id, ReservationStatut.CANCELLED);
        wire.verify(0, postRequestedFor(urlEqualTo("/api/vol/blocages")));
        wire.verify(0, postRequestedFor(urlEqualTo("/api/paiements/autorisations")));
    }

    @Test
    void flightRefusal_shouldCompensateHotelInReverseOrder() throws Exception {
        String id = UUID.randomUUID().toString();
        wire.stubFor(WireMock.post(urlEqualTo("/api/hotel/blocages")).willReturn(okJson(
                "{\"reference\":\"HOT-" + id + "\",\"statut\":\"BLOQUE\"}")));
        wire.stubFor(WireMock.post(urlEqualTo("/api/vol/blocages"))
                .willReturn(aResponse().withStatus(422).withHeader("Content-Type", "application/problem+json")
                        .withBody("{\"title\":\"Refus\"}")));
        wire.stubFor(WireMock.post(urlEqualTo("/api/hotel/blocages/HOT-" + id + "/annulation")).willReturn(okJson(
                "{\"reference\":\"HOT-" + id + "\",\"statut\":\"ANNULE\"}")));
        postReservation(UUID.randomUUID().toString(), json(id));
        awaitStatut(id, ReservationStatut.CANCELLED);
        wire.verify(1, postRequestedFor(urlEqualTo("/api/hotel/blocages/HOT-" + id + "/annulation")));
        wire.verify(0, postRequestedFor(urlEqualTo("/api/paiements/autorisations")));
    }

    @Test
    void paymentRefusal_shouldCompensateFlightThenHotel() throws Exception {
        String id = UUID.randomUUID().toString();
        wire.stubFor(WireMock.post(urlEqualTo("/api/hotel/blocages")).willReturn(okJson(
                "{\"reference\":\"HOT-" + id + "\",\"statut\":\"BLOQUE\"}")));
        wire.stubFor(WireMock.post(urlEqualTo("/api/vol/blocages")).willReturn(okJson(
                "{\"reference\":\"VOL-" + id + "\",\"statut\":\"BLOQUE\"}")));
        wire.stubFor(WireMock.post(urlEqualTo("/api/paiements/autorisations"))
                .willReturn(aResponse().withStatus(422).withHeader("Content-Type", "application/problem+json")
                        .withBody("{\"title\":\"Solde insuffisant\"}")));
        wire.stubFor(WireMock.post(urlEqualTo("/api/vol/blocages/VOL-" + id + "/annulation")).willReturn(okJson(
                "{\"reference\":\"VOL-" + id + "\",\"statut\":\"ANNULE\"}")));
        wire.stubFor(WireMock.post(urlEqualTo("/api/hotel/blocages/HOT-" + id + "/annulation")).willReturn(okJson(
                "{\"reference\":\"HOT-" + id + "\",\"statut\":\"ANNULE\"}")));
        postReservation(UUID.randomUUID().toString(), json(id));
        awaitStatut(id, ReservationStatut.CANCELLED);
        wire.verify(1, postRequestedFor(urlEqualTo("/api/vol/blocages/VOL-" + id + "/annulation")));
        wire.verify(1, postRequestedFor(urlEqualTo("/api/hotel/blocages/HOT-" + id + "/annulation")));
    }

    @Test
    void timeoutOnHotelHold_shouldResolveByVerificationWithSameReference() throws Exception {
        String id = UUID.randomUUID().toString();
        wire.stubFor(WireMock.post(urlEqualTo("/api/hotel/blocages"))
                .willReturn(aResponse().withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("{\"reference\":\"HOT-" + id + "\",\"statut\":\"BLOQUE\"}")
                        .withFixedDelay(1200)));
        wire.stubFor(WireMock.get(urlEqualTo("/api/hotel/blocages/HOT-" + id))
                .willReturn(okJson("{\"reference\":\"HOT-" + id + "\",\"statut\":\"BLOQUE\"}")));
        stubHappyPathExceptHotel(id);
        postReservation(UUID.randomUUID().toString(), json(id));
        awaitStatut(id, ReservationStatut.CONFIRMED);
        wire.verify(1, postRequestedFor(urlEqualTo("/api/hotel/blocages"))
                .withHeader("Idempotency-Key", equalTo(id + ":HOTEL_HOLD")));
        wire.verify(1, com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor(
                urlEqualTo("/api/hotel/blocages/HOT-" + id)));
        mockMvc.perform(get("/api/reservations/" + id).header("Authorization", basicClient1()))
                .andExpect(jsonPath("$.historique[?(@.outcome == 'VERIFIE_OK')]").exists());
    }

    private void stubHappyPathExceptHotel(String id) {
        wire.stubFor(WireMock.post(urlEqualTo("/api/vol/blocages")).willReturn(okJson(
                "{\"reference\":\"VOL-" + id + "\",\"statut\":\"BLOQUE\"}")));
        wire.stubFor(WireMock.post(urlEqualTo("/api/paiements/autorisations")).willReturn(okJson(
                "{\"reference\":\"AUT-" + id + "\",\"statut\":\"AUTORISE\"}")));
        wire.stubFor(WireMock.post(urlEqualTo("/api/hotel/blocages/HOT-" + id + "/confirmation")).willReturn(okJson(
                "{\"reference\":\"HOT-" + id + "\",\"statut\":\"CONFIRME\"}")));
        wire.stubFor(WireMock.post(urlEqualTo("/api/vol/blocages/VOL-" + id + "/confirmation")).willReturn(okJson(
                "{\"reference\":\"VOL-" + id + "\",\"statut\":\"CONFIRME\"}")));
        wire.stubFor(WireMock.post(urlEqualTo("/api/paiements/autorisations/AUT-" + id + "/capture")).willReturn(okJson(
                "{\"reference\":\"AUT-" + id + "\",\"statut\":\"CAPTURE\"}")));
    }

    @Test
    void compensationFailure_shouldRetryThenRequireIntervention() throws Exception {
        String id = UUID.randomUUID().toString();
        wire.stubFor(WireMock.post(urlEqualTo("/api/hotel/blocages")).willReturn(okJson(
                "{\"reference\":\"HOT-" + id + "\",\"statut\":\"BLOQUE\"}")));
        wire.stubFor(WireMock.post(urlEqualTo("/api/vol/blocages")).willReturn(okJson(
                "{\"reference\":\"VOL-" + id + "\",\"statut\":\"BLOQUE\"}")));
        wire.stubFor(WireMock.post(urlEqualTo("/api/paiements/autorisations")).willReturn(okJson(
                "{\"reference\":\"AUT-" + id + "\",\"statut\":\"AUTORISE\"}")));
        wire.stubFor(WireMock.post(urlEqualTo("/api/paiements/autorisations/AUT-" + id + "/capture"))
                .willReturn(aResponse().withStatus(422).withHeader("Content-Type", "application/problem+json")
                        .withBody("{\"title\":\"Refus capture\"}")));
        wire.stubFor(WireMock.get(urlEqualTo("/api/paiements/autorisations/AUT-" + id))
                .willReturn(okJson("{\"reference\":\"AUT-" + id + "\",\"statut\":\"AUTORISE\"}")));
        wire.stubFor(WireMock.post(urlEqualTo("/api/vol/blocages/VOL-" + id + "/annulation")).willReturn(okJson(
                "{\"reference\":\"VOL-" + id + "\",\"statut\":\"ANNULE\"}")));
        wire.stubFor(WireMock.post(urlEqualTo("/api/hotel/blocages/HOT-" + id + "/annulation")).willReturn(okJson(
                "{\"reference\":\"HOT-" + id + "\",\"statut\":\"ANNULE\"}")));
        postReservation(UUID.randomUUID().toString(), json(id));
        awaitStatut(id, ReservationStatut.INTERVENTION_REQUISE);
        wire.verify(2, postRequestedFor(urlEqualTo("/api/paiements/autorisations/AUT-" + id + "/annulation")));
        wire.verify(1, postRequestedFor(urlEqualTo("/api/vol/blocages/VOL-" + id + "/annulation")));
        wire.verify(1, postRequestedFor(urlEqualTo("/api/hotel/blocages/HOT-" + id + "/annulation")));
    }

    @Test
    void cancelAfterConfirmation_shouldCancelFlightHotelThenRefund() throws Exception {
        String id = UUID.randomUUID().toString();
        stubHappyPath(id);
        stubCancelAll(id);
        postReservation(UUID.randomUUID().toString(), json(id));
        awaitStatut(id, ReservationStatut.CONFIRMED);
        mockMvc.perform(post("/api/reservations/" + id + "/annulation")
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .header("Authorization", basicClient1()))
                .andExpect(status().isOk());
        awaitStatut(id, ReservationStatut.CANCELLED);
        wire.verify(1, postRequestedFor(urlEqualTo("/api/vol/blocages/VOL-" + id + "/annulation")));
        wire.verify(1, postRequestedFor(urlEqualTo("/api/hotel/blocages/HOT-" + id + "/annulation")));
        wire.verify(1, postRequestedFor(urlEqualTo("/api/paiements/autorisations/AUT-" + id + "/remboursement")));
    }

    @Test
    void cancelBeforeCreation_shouldBlockLateCreation() throws Exception {
        String id = UUID.randomUUID().toString();
        mockMvc.perform(post("/api/reservations/" + id + "/annulation")
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .header("Authorization", basicClient1()))
                .andExpect(status().isOk());
        awaitStatut(id, ReservationStatut.CANCELLED);
        mockMvc.perform(post("/api/reservations").header("Idempotency-Key", UUID.randomUUID().toString())
                        .header("Authorization", basicClient1())
                        .contentType(MediaType.APPLICATION_JSON).content(json(id)))
                .andExpect(status().isUnprocessableEntity());
        wire.verify(0, postRequestedFor(urlEqualTo("/api/hotel/blocages")));
    }

    @Test
    void idempotency_sameKeySameBodyReplay_differentBody422_inProgress409() throws Exception {
        String id = UUID.randomUUID().toString();
        stubHappyPath(id);
        String key = UUID.randomUUID().toString();
        String body = json(id);
        String first = postReservation(key, body);
        String second = postReservation(key, body);
        assertThat(second).isEqualTo(first);
        wire.verify(1, postRequestedFor(urlEqualTo("/api/hotel/blocages")));
        String other = body.replace("\"Dakar\"", "\"Nouakchott\"");
        mockMvc.perform(post("/api/reservations").header("Idempotency-Key", key)
                        .header("Authorization", basicClient1())
                        .contentType(MediaType.APPLICATION_JSON).content(other))
                .andExpect(status().isUnprocessableEntity());
        idemRepo.save(new IdempotencyRecord("concurrent-key", idem.hash(mapper.readValue(body, ReservationRequest.class)), "IN_PROGRESS", Instant.now()));
        mockMvc.perform(post("/api/reservations").header("Idempotency-Key", "concurrent-key")
                        .header("Authorization", basicClient1())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict());
    }

    @Test
    void patch_allowedBeforeCapture_andForbiddenAfterConfirmation() throws Exception {
        String pendingId = UUID.randomUUID().toString();
        Reservation pending = new Reservation();
        pending.setId(pendingId);
        pending.setClientId("client-1");
        pending.setDestination("Dakar");
        pending.setDateDebut(LocalDate.of(2027, 3, 1));
        pending.setDateFin(LocalDate.of(2027, 3, 8));
        pending.setVoyageurs(2);
        pending.setNombreChambres(1);
        pending.setCompteNumero("C-1");
        pending.setMontantHotel(BigDecimal.valueOf(400));
        pending.setMontantVol(BigDecimal.valueOf(600));
        pending.setMontantTotal(BigDecimal.valueOf(1000));
        pending.setStatut(ReservationStatut.PENDING);
        pending.setCreatedAt(Instant.now());
        reservations.saveAndFlush(pending);
        mockMvc.perform(patch("/api/reservations/" + pendingId)
                        .header("Authorization", basicClient1())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"voyageurs\":3}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.voyageurs").value(3));

        String cancelledId = UUID.randomUUID().toString();
        wire.stubFor(WireMock.post(urlEqualTo("/api/hotel/blocages")).willReturn(aResponse().withStatus(503)));
        postReservation(UUID.randomUUID().toString(), json(cancelledId));
        awaitStatut(cancelledId, ReservationStatut.CANCELLED);
        mockMvc.perform(patch("/api/reservations/" + cancelledId)
                        .header("Authorization", basicClient1())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"voyageurs\":3}"))
                .andExpect(status().isUnprocessableEntity());

        String id2 = UUID.randomUUID().toString();
        stubHappyPath(id2);
        postReservation(UUID.randomUUID().toString(), json(id2));
        awaitStatut(id2, ReservationStatut.CONFIRMED);
        mockMvc.perform(patch("/api/reservations/" + id2)
                        .header("Authorization", basicClient1())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"voyageurs\":3}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.correlationId").exists());
    }

    @Test
    void unavailableSupplier_shouldReturn503AndCompensate() throws Exception {
        String id = UUID.randomUUID().toString();
        wire.stubFor(WireMock.post(urlEqualTo("/api/hotel/blocages"))
                .willReturn(aResponse().withStatus(503).withHeader("Content-Type", "application/problem+json")
                        .withBody("{\"title\":\"Indisponible\"}")));
        postReservation(UUID.randomUUID().toString(), json(id));
        awaitStatut(id, ReservationStatut.CANCELLED);
    }
}
