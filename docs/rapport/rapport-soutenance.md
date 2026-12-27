# Rapport de soutenance — Projet Services Web / SOA

## 1. Informations générales

- **Projet** : `soa-microservices-v1` (évolution V2 — Tour Operator)
- **Membres du groupe** :
  - Cheikh Ahmed Zenvour
  - Anwar Ben Brahim
  - Yessine Adil
- **Dépôt Git** : `https://github.com/chahmed12/tour-operator-platform.git` (branche `main`)
- **Date** : 2026-12-26

## 2. Architecture globale

5 microservices Spring Boot 3.3.5 (Java 21) autonomes, chacun avec sa base H2 fichier et son port :

| Service | Port | Base H2 (fichier) | Endpoints principaux |
|---|---|---|---|
| `booking-service` | `8080` | `file:./data/bookingdb` | `/api/reservations` |
| `payment-service` | `8081` | `file:./data/paymentdb` | `/api/comptes`, `/api/paiements/autorisations` |
| `hotel-service` | `8082` | `file:./data/hoteldb` | `/api/chambres`, `/api/hotel/blocages` |
| `flight-service` | `8083` | `file:./data/flightdb` | `/api/vols`, `/api/vol/blocages` |
| `catalog-service` | `8084` | `file:./data/catalogdb` | `/api/sejours`, `/api/sejours/{id}/devis`, `/api/devis/{id}` |

Orchestration des conteneurs via [docker-compose.yml](../../docker-compose.yml), healthchecks Actuator (`/actuator/health`) et volumes H2 persistants.

## 3. Documentation des APIs

Les APIs sont documentées via Swagger/OpenAPI (Springdoc 2.6.0) :

- `http://localhost:8080/swagger-ui.html` (`booking-service`)
- `http://localhost:8081/swagger-ui.html` (`payment-service`)
- `http://localhost:8082/swagger-ui.html` (`hotel-service`)
- `http://localhost:8083/swagger-ui.html` (`flight-service`)
- `http://localhost:8084/swagger-ui.html` (`catalog-service`)

Guide de démonstration `curl` V2 : [demo.md](../demo.md).
Collection Postman V1 (CRUD de base) : [soa-microservices-v1.postman_collection.json](../../postman/soa-microservices-v1.postman_collection.json).

## 4. Bonnes pratiques et patterns (Web Services)

- Architecture en couches : `Controller -> Service / Orchestrator -> Repository -> Entity -> H2`.
- DTO Request/Response séparés, validation Jakarta (`@Valid`).
- Gestion d'erreurs centralisée via `@RestControllerAdvice` au format **RFC 9457 `ProblemDetail`** (`application/problem+json`) avec `X-Correlation-Id` et `500` générique sans fuite de message interne.
- Codes HTTP : `200`, `201 + Location`, `202 + Location`, `204`, `400`, `401`, `404`, `409`, `422`, `503`, `500`.
- Injection par constructeur, transactions `@Transactional`, verrouillage optimiste `@Version` et mises à jour atomiques de stock/solde.
- Sécurité : HTTP Basic + cloisonnement par client sur `booking-service`, clé inter-services `X-Service-Key` sur `hotel`/`flight`/`payment`, console H2 désactivée.

## 5. Microservice de réservation de tour (SOA)

`booking-service` orchestre `hotel-service`, `flight-service` et `payment-service` via une saga persistée (`SagaOrchestrator`) :

- **Étapes nominales** : `hotelHold` → `flightHold` → `paymentAuthorize` → `hotelConfirm` → `flightConfirm` → `paymentCapture` (point de non-retour) → `CONFIRMED`.
- **Tolérance aux pannes (Resilience4j)** : décorateurs `TimeLimiter (interne) -> CircuitBreaker -> Retry (externe)` sur opérations idempotentes ; après un timeout, seconde tentative Resilience4j puis, si le résultat reste inconnu, vérification par référence (`GET`, sans retry) et rejeu idempotent.
- **Compensation et annulation** : avant capture, compensation en ordre inverse (`payment -> flight -> hotel`) → `CANCELLED` ; après capture, annulation vol + hôtel puis remboursement paiement ; reprise automatique au redémarrage (`StartupRecovery`) et bascule en `INTERVENTION_REQUISE` si les tentatives échouent.
- **Profil `demo`** : endpoints `/api/admin/simulation` pour injecter `NORMAL`, `REFUS`, `LENT`, `INDISPONIBLE`, `REPONSE_PERDUE`.

## 6. Procédure de mise en marche

```powershell
$env:JAVA_HOME="C:\Program Files\Microsoft\jdk-21.0.11.10-hotspot"
docker compose up --build -d
```

Vérification :

```powershell
docker compose ps
curl http://localhost:8080/actuator/health
```

## 7. Tests et validation

- `mvn test` (ou `mvn -o test`) dans chaque service.
- Total dans le code : **146 méthodes `@Test`** réparties sur 23 classes de test (`booking`: 19, `catalog`: 21, `hotel`: 35, `flight`: 37, `payment`: 34) couvrant tests unitaires (Mockito), web (MockMvc) et intégration (H2 + WireMock).

## 8. Captures et preuves

Les captures de [docs/screenshots/](../screenshots/README.md) montrent les 5 services `healthy` (`docker compose ps`), une saga réussie (`CONFIRMED`), une saga compensée après refus du paiement (`CANCELLED`) et le Swagger UI de `booking-service`.

## 9. Conclusion

Le projet livre 5 microservices REST autonomes, sécurisés, testés et documentés, avec persistance H2 fichier, orchestration Saga persistée, idempotence et tolérance aux pannes Resilience4j.
