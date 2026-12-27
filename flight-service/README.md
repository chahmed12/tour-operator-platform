# flight-service

Microservice **vols** : gestion des vols (CRUD V1) et des blocages de sièges pour la saga (V2), avec base H2 fichier, concurrence optimiste/atomique, idempotence et simulation de pannes (`demo`).

| Caractéristique | Valeur |
|---|---|
| Domaine | Transport aérien |
| Entités | `Vol`, `BlocageVol`, `IdempotencyRecord` |
| Port | `8083` |
| Base | `jdbc:h2:file:./data/flightdb;DB_CLOSE_ON_EXIT=FALSE` (console H2 désactivée) |
| Package | `com.demo.flight` |
| Sécurité | En-tête `X-Service-Key` requis sur `/api/**` (`${SERVICE_API_KEY:dev-service-key}`) |

## Architecture

```mermaid
flowchart LR
    C["Client / booking-service"] --> SKF["ServiceKeyFilter (X-Service-Key)"]
    SKF --> VC["VolController"]
    SKF --> BC["BlocageController"]
    VC --> VS["VolService"] --> VR["VolRepository"]
    BC --> BO["BlocageOrchestrator"] --> BS["BlocageService"] --> BR["BlocageVolRepository"]
    VR & BR --> DB[("H2 fichier flightdb")]
```

## Endpoints

Tous les endpoints `/api/**` requièrent l'en-tête `X-Service-Key` (retourne `401 ProblemDetail` sinon).

### CRUD Vols (V1)

| Méthode | URL | Description | Codes |
|---|---|---|---|
| `POST` | `/api/vols` | Ajouter un vol | `201`, `400`, `401`, `409` |
| `GET` | `/api/vols` | Lister les vols | `200`, `401` |
| `GET` | `/api/vols/{id}` | Consulter un vol | `200`, `401`, `404` |
| `PUT` | `/api/vols/{id}` | Modifier un vol | `200`, `400`, `401`, `404`, `409` |
| `DELETE` | `/api/vols/{id}` | Supprimer un vol | `204`, `401`, `404` |

### Blocages Saga (V2)

| Méthode | URL | Description | Codes |
|---|---|---|---|
| `POST` | `/api/vol/blocages` | Bloquer des sièges (`Idempotency-Key` obligatoire) | `201`, `400`, `401`, `404`, `409`, `422` |
| `POST` | `/api/vol/blocages/{reference}/confirmation` | Confirmer un blocage (`Idempotency-Key`) | `200`, `401`, `404`, `409`, `422` |
| `POST` | `/api/vol/blocages/{reference}/annulation` | Annuler un blocage et libérer les sièges (`Idempotency-Key`) | `200`, `401`, `404`, `422` |
| `GET` | `/api/vol/blocages/{reference}` | Consulter un blocage par référence | `200`, `401`, `404` |
| `GET` | `/api/vol/blocages?reservationId=...` | Lister les blocages d'une réservation | `200`, `401` |

### Simulation de pannes (`@Profile("demo")`)

| Méthode | URL | Description |
|---|---|---|
| `POST` | `/api/admin/simulation` | Configurer le mode (`NORMAL`, `REFUS`, `LENT`, `INDISPONIBLE`, `REPONSE_PERDUE`) |
| `POST` | `/api/admin/simulation/reset` | Réinitialiser en mode `NORMAL` |

## Format d'erreur (RFC 9457 `ProblemDetail`)

```json
{
  "type": "about:blank",
  "title": "Conflict",
  "status": 409,
  "detail": "Un vol avec le numero 'AF-1234' existe deja",
  "instance": "/api/vols",
  "timestamp": "2026-12-26T20:00:00+01:00",
  "path": "/api/vols",
  "correlationId": "..."
}
```

## Démarrage

```powershell
$env:JAVA_HOME="C:\Program Files\Microsoft\jdk-21.0.11.10-hotspot"
mvn spring-boot:run
# Swagger : http://localhost:8083/swagger-ui.html
# Health  : http://localhost:8083/actuator/health
```

## Tests

```powershell
mvn test
```

| Classe de test | Type | `@Test` |
|---|---|---|
| `VolServiceTest` | Unitaire (Mockito) | 10 |
| `VolControllerTest` | Web (MockMvc) | 14 |
| `VolIntegrationTest` | Intégration CRUD + H2 | 2 |
| `BlocageIntegrationTest` | Intégration blocages, idempotence, concurrence | 7 |
| `BlocageExpirationTest` | Intégration expiration TTL des blocages | 1 |
| `ServiceKeyIntegrationTest` | Intégration sécurité `X-Service-Key` | 3 |
| **Total** | | **37** |

## Voir aussi

- [README racine](../README.md)
- [Architecture](../docs/architecture/architecture.md)
- [Guide de démonstration](../docs/demo.md)
