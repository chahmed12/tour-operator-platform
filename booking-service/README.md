# booking-service

Microservice orchestrateur de **réservations** (V2 Tour Operator) : orchestre la saga distribuée entre `hotel-service`, `flight-service` et `payment-service`, avec tolérance aux pannes Resilience4j et persistance H2 fichier.

| Caractéristique | Valeur |
|---|---|
| Domaine | Orchestration / Réservations |
| Entités | `Reservation`, `SagaEvent`, `IdempotencyRecord` |
| Port | `8080` |
| Base | `jdbc:h2:file:./data/bookingdb;DB_CLOSE_ON_EXIT=FALSE` (console H2 désactivée) |
| Package | `com.demo.booking` |
| Sécurité | HTTP Basic sur `/api/**` (`client-1`, `client-2`), cloisonnement par `clientId` |

## Architecture

```mermaid
flowchart LR
    C["Client (Basic Auth)"] --> Ctl["ReservationController"]
    Ctl --> Idem["IdempotencyHelper"]
    Ctl --> Orch["SagaOrchestrator"]
    Orch --> SC["SupplierClient (Resilience4j)"]
    SC -->|"X-Service-Key"| SUP["hotel / flight / payment"]
    Orch --> Repo["ReservationRepository / SagaEventRepository"]
    Repo --> DB[("H2 fichier bookingdb")]
```

## Endpoints

Authentification HTTP Basic requise sur `/api/reservations/**` (`client-1` / `${BOOKING_CLIENT_PASSWORD:client-dev}`, `client-2` / `${BOOKING_CLIENT2_PASSWORD:client2-dev}`).

| Méthode | URL | Description | Codes |
|---|---|---|---|
| `POST` | `/api/reservations` | Créer une réservation (`Idempotency-Key` obligatoire) | `202`, `400`, `401`, `409`, `422` |
| `GET` | `/api/reservations/{id}` | Consulter l'état et l'historique `SagaEvent` | `200`, `401`, `404` |
| `PATCH` | `/api/reservations/{id}` | Modifier avant engagement (`PENDING`, `HOTEL_HELD`, `FLIGHT_HELD`) | `200`, `400`, `401`, `404`, `422` |
| `POST` | `/api/reservations/{id}/annulation` | Demander l'annulation (`Idempotency-Key` obligatoire, supporte tombstone) | `200`, `400`, `401`, `404` |
| `POST` | `/api/reservations/{id}/reprendre` | Reprendre manuellement une saga | `200`, `401`, `404` |
| `GET` | `/actuator/health` | Sonde de santé | `200` |

## Exemple — Création (`202 Accepted`)

```http
POST /api/reservations
Authorization: Basic Y2xpZW50LTE6Y2xpZW50LWRldg==
Idempotency-Key: idem-res-001
Content-Type: application/json

{
  "id": "11111111-1111-1111-1111-111111111111",
  "destination": "Nouakchott",
  "sejourId": "1",
  "dateDebut": "2026-07-10",
  "dateFin": "2026-07-14",
  "voyageurs": 2,
  "chambreId": 1,
  "volId": 1,
  "nombreChambres": 1,
  "compteNumero": "ACC-0001",
  "montantHotel": 260.00,
  "montantVol": 760.00
}
```

```http
HTTP/1.1 202 Accepted
Location: /api/reservations/11111111-1111-1111-1111-111111111111

{
  "id": "11111111-1111-1111-1111-111111111111",
  "statut": "PENDING",
  "location": "/api/reservations/11111111-1111-1111-1111-111111111111"
}
```

## Démarrage

```powershell
$env:JAVA_HOME="C:\Program Files\Microsoft\jdk-21.0.11.10-hotspot"
mvn spring-boot:run
# Swagger : http://localhost:8080/swagger-ui.html
# Health  : http://localhost:8080/actuator/health
```

Variables d'environnement principales : `SERVICE_API_KEY`, `BOOKING_DB_PASSWORD`, `BOOKING_CLIENT_PASSWORD`, `BOOKING_CLIENT2_PASSWORD`, `HOTEL_SERVICE_URL`, `FLIGHT_SERVICE_URL`, `PAYMENT_SERVICE_URL`, `CATALOG_SERVICE_URL`.

## Tests

```powershell
mvn test
```

| Classe de test | Type | `@Test` |
|---|---|---|
| `SagaStateMachineTest` | Unitaire (machine à états) | 3 |
| `SagaIntegrationTest` | Intégration (Spring Boot + H2 + WireMock) | 11 |
| `SecurityIntegrationTest` | Intégration sécurité (Basic Auth + cloisonnement) | 5 |
| **Total** | | **19** |

## Voir aussi

- [README racine](../README.md)
- [Architecture](../docs/architecture/architecture.md)
- [Patterns (Saga & Resilience4j)](../docs/patterns.md)
