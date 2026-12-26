# Captures et preuves d'exécution

Captures réalisées sur `booking-service` (`http://localhost:8080/swagger-ui.html`) montrant l'orchestration asynchrone, la corrélation (`X-Correlation-Id`), l'idempotence (`Idempotency-Key`), la compensation (`statut: CANCELLED`) et l'historique `SagaEvent`.

## 1. Vue d'ensemble des endpoints `booking-service` (Swagger UI)

![Endpoints ReservationController](swagger-booking-endpoints.png)

## 2. Création d'une réservation (`POST /api/reservations` → `202 Accepted`)

Réponse immédiate `202 Accepted`, en-tête `Location` et `x-correlation-id` :

![Création réservation 202 Accepted](booking-create-202.png)

## 3. Annulation avec `Idempotency-Key` (`POST /api/reservations/{id}/annulation`)

![Paramètres annulation Idempotency-Key](booking-cancel-params.png)

![Réponse annulation 200 OK](booking-cancel-200.png)

## 4. Consultation de l'état final et de l'historique (`GET /api/reservations/{id}`)

![Consultation réservation annulée](booking-get-cancelled-200.png)

## 5. Reprise manuelle de la saga (`POST /api/reservations/{id}/reprendre`)

![Reprise manuelle saga](booking-resume-200.png)

---

### Captures complémentaires optionnelles (si besoin pour la soutenance)
- `docker-compose-ps.png` : sortie de `docker compose ps` (5 services `healthy`)
- `swagger-suppliers.png` : Swagger UI des services `payment` (`8081`), `hotel` (`8082`), `flight` (`8083`), `catalog` (`8084`)
- `saga-confirmed.png` : réponse `GET /api/reservations/{id}` avec `statut: CONFIRMED`
