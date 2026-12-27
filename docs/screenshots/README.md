# Captures et preuves d'exécution

Captures réalisées sur `booking-service` (`http://localhost:8080/swagger-ui.html`) montrant l'orchestration asynchrone, la corrélation (`X-Correlation-Id`), l'idempotence (`Idempotency-Key`), la compensation (`statut: CANCELLED`) et l'historique `SagaEvent`.

## Exécution complète (Docker Compose)

### Les 5 services `healthy`

![docker-compose-ps](docker-compose-ps.png)

### Saga réussie : `CONFIRMED`

![saga-confirmed](saga-confirmed.png)

### Saga réussie : historique (1)

![saga-confirmed-historique-1](saga-confirmed-historique-1.png)

### Saga réussie : historique (2)

![saga-confirmed-historique-2](saga-confirmed-historique-2.png)

### Saga compensée : `CANCELLED`

![saga-compensation](saga-compensation.png)

### Saga compensée : historique (1)

![saga-compensation-historique-1](saga-compensation-historique-1.png)

### Saga compensée : historique (2)

![saga-compensation-historique-2](saga-compensation-historique-2.png)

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
