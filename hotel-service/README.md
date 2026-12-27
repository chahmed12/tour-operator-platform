# hotel-service

Microservice **hôtelier** : gestion des chambres (CRUD V1) et des blocages de chambres pour la saga (V2), avec base H2 fichier, concurrence optimiste/atomique, idempotence et simulation de pannes (`demo`).

| Caractéristique | Valeur |
|---|---|
| Domaine | Hôtellerie |
| Entités | `Chambre`, `BlocageHotel`, `IdempotencyRecord` |
| Port | `8082` |
| Base | `jdbc:h2:file:./data/hoteldb;DB_CLOSE_ON_EXIT=FALSE` (console H2 désactivée) |
| Package | `com.demo.hotel` |
| Sécurité | En-tête `X-Service-Key` requis sur `/api/**` (`${SERVICE_API_KEY:dev-service-key}`) |

## Architecture

```mermaid
flowchart LR
    C["Client / booking-service"] --> SKF["ServiceKeyFilter (X-Service-Key)"]
    SKF --> CC["ChambreController"]
    SKF --> BC["BlocageController"]
    CC --> CS["ChambreService"] --> CR["ChambreRepository"]
    BC --> BO["BlocageOrchestrator"] --> BS["BlocageService"] --> BR["BlocageHotelRepository"]
    CR & BR --> DB[("H2 fichier hoteldb")]
```

## Endpoints

Tous les endpoints `/api/**` requièrent l'en-tête `X-Service-Key` (retourne `401 ProblemDetail` sinon).

### CRUD Chambres (V1)

| Méthode | URL | Description | Codes |
|---|---|---|---|
| `POST` | `/api/chambres` | Ajouter une chambre | `201`, `400`, `401` |
| `GET` | `/api/chambres` | Lister les chambres | `200`, `401` |
| `GET` | `/api/chambres/{id}` | Consulter une chambre | `200`, `401`, `404` |
| `PUT` | `/api/chambres/{id}` | Modifier une chambre | `200`, `400`, `401`, `404` |
| `DELETE` | `/api/chambres/{id}` | Supprimer une chambre | `204`, `401`, `404` |

### Blocages Saga (V2)

| Méthode | URL | Description | Codes |
|---|---|---|---|
| `POST` | `/api/hotel/blocages` | Bloquer des chambres (`Idempotency-Key` obligatoire) | `201`, `400`, `401`, `404`, `409`, `422` |
| `POST` | `/api/hotel/blocages/{reference}/confirmation` | Confirmer un blocage (`Idempotency-Key`) | `200`, `401`, `404`, `409`, `422` |
| `POST` | `/api/hotel/blocages/{reference}/annulation` | Annuler un blocage et libérer le stock (`Idempotency-Key`) | `200`, `401`, `404`, `422` |
| `GET` | `/api/hotel/blocages/{reference}` | Consulter un blocage par référence | `200`, `401`, `404` |
| `GET` | `/api/hotel/blocages?reservationId=...` | Lister les blocages d'une réservation | `200`, `401` |

### Simulation de pannes (`@Profile("demo")`)

| Méthode | URL | Description |
|---|---|---|
| `POST` | `/api/admin/simulation` | Configurer le mode (`NORMAL`, `REFUS`, `LENT`, `INDISPONIBLE`, `REPONSE_PERDUE`) |
| `POST` | `/api/admin/simulation/reset` | Réinitialiser en mode `NORMAL` |

## Format d'erreur (RFC 9457 `ProblemDetail`)

```json
{
  "type": "about:blank",
  "title": "Resource not found",
  "status": 404,
  "detail": "Aucune chambre trouvee avec l'id 999",
  "instance": "/api/chambres/999",
  "timestamp": "2026-12-26T20:00:00+01:00",
  "path": "/api/chambres/999",
  "correlationId": "..."
}
```

## Démarrage

```powershell
$env:JAVA_HOME="C:\Program Files\Microsoft\jdk-21.0.11.10-hotspot"
mvn spring-boot:run
# Swagger : http://localhost:8082/swagger-ui.html
# Health  : http://localhost:8082/actuator/health
```

## Tests

```powershell
mvn test
```

| Classe de test | Type | `@Test` |
|---|---|---|
| `ChambreServiceTest` | Unitaire (Mockito) | 8 |
| `ChambreControllerTest` | Web (MockMvc) | 13 |
| `ChambreIntegrationTest` | Intégration CRUD + H2 | 2 |
| `BlocageIntegrationTest` | Intégration blocages, idempotence, concurrence | 7 |
| `BlocageExpirationTest` | Intégration expiration TTL des blocages | 1 |
| `ServiceKeyIntegrationTest` | Intégration sécurité `X-Service-Key` | 4 |
| **Total** | | **35** |

## Voir aussi

- [README racine](../README.md)
- [Architecture](../docs/architecture/architecture.md)
- [Guide de démonstration](../docs/demo.md)
