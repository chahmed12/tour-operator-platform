# payment-service

Microservice de **paiement** : gestion des comptes bancaires (CRUD V1) et des autorisations/captures/annulations/remboursements pour la saga (V2), avec base H2 fichier, concurrence optimiste/atomique, idempotence et simulation de pannes (`demo`).

| Caractéristique | Valeur |
|---|---|
| Domaine | Paiement |
| Entités | `Compte`, `Autorisation`, `IdempotencyRecord` |
| Port | `8081` |
| Base | `jdbc:h2:file:./data/paymentdb;DB_CLOSE_ON_EXIT=FALSE` (console H2 désactivée) |
| Package | `com.demo.payment` |
| Sécurité | En-tête `X-Service-Key` requis sur `/api/**` (`${SERVICE_API_KEY:dev-service-key}`) |

## Architecture

```mermaid
flowchart LR
    C["Client / booking-service"] --> SKF["ServiceKeyFilter (X-Service-Key)"]
    SKF --> CC["CompteController"]
    SKF --> AC["AutorisationController"]
    CC --> CS["CompteService"] --> CR["CompteRepository"]
    AC --> AO["AutorisationOrchestrator"] --> AS["AutorisationService"] --> AR["AutorisationRepository"]
    CR & AR --> DB[("H2 fichier paymentdb")]
```

## Endpoints

Tous les endpoints `/api/**` requièrent l'en-tête `X-Service-Key` (retourne `401 ProblemDetail` sinon).

### CRUD Comptes (V1)

| Méthode | URL | Description | Codes |
|---|---|---|---|
| `POST` | `/api/comptes` | Créer un compte | `201`, `400`, `401`, `409` |
| `GET` | `/api/comptes` | Lister les comptes | `200`, `401` |
| `GET` | `/api/comptes/{id}` | Consulter un compte | `200`, `401`, `404` |
| `PUT` | `/api/comptes/{id}` | Modifier un compte | `200`, `400`, `401`, `404`, `409` |
| `DELETE` | `/api/comptes/{id}` | Supprimer un compte | `204`, `401`, `404` |

### Autorisations Saga (V2)

| Méthode | URL | Description | Codes |
|---|---|---|---|
| `POST` | `/api/paiements/autorisations` | Autoriser et réserver le montant (`Idempotency-Key` obligatoire) | `201`, `400`, `401`, `404`, `409`, `422` |
| `POST` | `/api/paiements/autorisations/{reference}/capture` | Capturer le paiement (`Idempotency-Key`) | `200`, `401`, `404`, `422` |
| `POST` | `/api/paiements/autorisations/{reference}/annulation` | Annuler une autorisation et recréditer (`Idempotency-Key`) | `200`, `401`, `404`, `422` |
| `POST` | `/api/paiements/autorisations/{reference}/remboursement` | Rembourser un paiement capturé (`Idempotency-Key`) | `200`, `401`, `404`, `422` |
| `GET` | `/api/paiements/autorisations/{reference}` | Consulter une autorisation par référence | `200`, `401`, `404` |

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
  "detail": "Un compte avec le numero 'ACC-0001' existe deja",
  "instance": "/api/comptes",
  "timestamp": "2026-12-26T20:00:00+01:00",
  "path": "/api/comptes",
  "correlationId": "..."
}
```

## Démarrage

```powershell
$env:JAVA_HOME="C:\Program Files\Microsoft\jdk-21.0.11.10-hotspot"
mvn spring-boot:run
# Swagger : http://localhost:8081/swagger-ui.html
# Health  : http://localhost:8081/actuator/health
```

## Tests

```powershell
mvn test
```

| Classe de test | Type | `@Test` |
|---|---|---|
| `CompteServiceTest` | Unitaire (Mockito) | 10 |
| `CompteControllerTest` | Web (MockMvc) | 14 |
| `CompteIntegrationTest` | Intégration CRUD + H2 | 2 |
| `AutorisationIntegrationTest` | Intégration autorisation, capture, annulation, remboursement, concurrence | 6 |
| `ServiceKeyIntegrationTest` | Intégration sécurité `X-Service-Key` | 2 |
| **Total** | | **34** |

## Voir aussi

- [README racine](../README.md)
- [Architecture](../docs/architecture/architecture.md)
- [Guide de démonstration](../docs/demo.md)
