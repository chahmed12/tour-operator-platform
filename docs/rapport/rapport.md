# Rapport de projet

## SOA / Microservices — Plateforme Tour Operator (V1 → V2)

---

## 1. Introduction et contexte

Ce projet a été réalisé dans un cadre universitaire pour concevoir et faire évoluer une architecture de **microservices REST indépendants** :

- **V1 (base initiale)** : 3 microservices CRUD autonomes (`payment-service`, `hotel-service`, `flight-service`) avec une table par service.
- **V2 (évolution Tour Operator)** : passage à **5 microservices** avec ajout de `catalog-service` et `booking-service`, persistance H2 fichier, gestion des blocages/autorisations avec concurrence et expiration, orchestration **Saga** avec compensation, **Resilience4j**, idempotence persistée, format d'erreur **RFC 9457 `ProblemDetail`**, sécurité (`Basic Auth` + `X-Service-Key`) et **Docker Compose**.

## 2. Objectifs

- Appliquer les principes SOA et microservices (autonomie, faible couplage, bases isolées).
- Construire des API REST propres avec validation, idempotence et erreurs standardisées RFC 9457.
- Orchestrer une transaction distribuée via le pattern **Saga** avec compensation en ordre inverse et point de non-retour.
- Gérer les défaillances réseau et pannes simulées (timeouts, retries sur opérations idempotentes, circuit breaker, reprise au redémarrage).
- Sécuriser les échanges client et inter-services.
- Conteneuriser et documenter l'ensemble de la plateforme.

## 3. Périmètre V2

**Inclus** : 5 microservices Spring Boot, 5 bases H2 fichier, CRUD V1 conservé + endpoints métier V2 (catalogue/devis, blocages hôtel/vol, autorisations/captures/remboursements, réservations Saga), validation, RFC 9457 `ProblemDetail`, `X-Correlation-Id`, idempotence, Resilience4j, sécurité Basic + `X-Service-Key`, profil `demo` de simulation de pannes, Docker Compose, tests unitaires/web/intégration et documentation UML.

**Exclu (assumé)** : API Gateway dédiée, broker de messages (Kafka/RabbitMQ), Kubernetes.

## 4. Technologies et justification

| Élément | Technologie | Justification |
|---|---|---|
| Langage | Java 21 | LTS |
| Framework | Spring Boot 3.3.5 | Auto-configuration, starters, Tomcat embarqué |
| API REST | Spring Web / `RestClient` | Contrôleurs REST + client HTTP inter-services |
| Persistance | Spring Data JPA / Hibernate | Repositories dérivés, requêtes atomiques, `@Version` |
| Base de données | H2 (mode fichier `./data/*db`) | Zéro installation externe, persistance locale et via volumes Docker |
| Résilience | Resilience4j 2.2.0 | `TimeLimiter`, `CircuitBreaker`, `Retry` |
| Sécurité | Spring Security (`booking`) + `OncePerRequestFilter` (`X-Service-Key`) | Authentification Basic clients et clé inter-services |
| Observabilité | Spring Boot Actuator + MDC (`X-Correlation-Id`) | Sondes `/actuator/health` et corrélation des logs |
| Documentation API | Springdoc OpenAPI 2.6.0 | Swagger UI par service |
| Tests | JUnit 5, Mockito, MockMvc, SpringBootTest, WireMock | Tests unitaires, web, intégration et simulation de pannes |
| Conteneurisation | Docker + Docker Compose | Build et orchestration des 5 services |
| Build | Maven | Standard multi-projets |

> Lombok n'est pas utilisé : tout le code (entités, DTO, constructeurs, accesseurs) est écrit explicitement.

## 5. Architecture globale

Chaque service est autonome (projet Maven, JVM, base H2 fichier, port) :

```text
Client REST
   |-- (public) -------------> catalog-service (:8084)
   '-- (HTTP Basic) ---------> booking-service (:8080)
                                  |-- (X-Service-Key) --> hotel-service (:8082)
                                  |-- (X-Service-Key) --> flight-service (:8083)
                                  '-- (X-Service-Key) --> payment-service (:8081)
```

Détails : [architecture.md](../architecture/architecture.md), [02-architecture-globale.md](../uml/02-architecture-globale.md), [03-composants.md](../uml/03-composants.md).

| Service | Port | Base H2 | Endpoints principaux |
|---|---|---|---|
| `booking-service` | `8080` | `file:./data/bookingdb` | `/api/reservations` |
| `payment-service` | `8081` | `file:./data/paymentdb` | `/api/comptes`, `/api/paiements/autorisations` |
| `hotel-service` | `8082` | `file:./data/hoteldb` | `/api/chambres`, `/api/hotel/blocages` |
| `flight-service` | `8083` | `file:./data/flightdb` | `/api/vols`, `/api/vol/blocages` |
| `catalog-service` | `8084` | `file:./data/catalogdb` | `/api/sejours`, `/api/sejours/{id}/devis`, `/api/devis/{id}` |

## 6. Modélisation

| Service | Entités principales |
|---|---|
| `booking-service` | `Reservation` (`@Version`, machine à états `ReservationStatut`), `SagaEvent`, `IdempotencyRecord` |
| `payment-service` | `Compte` (`numero` unique, `solde >= 0`, `@Version`), `Autorisation`, `IdempotencyRecord` |
| `hotel-service` | `Chambre` (`@Version`), `BlocageHotel` (TTL / expiration), `IdempotencyRecord` |
| `flight-service` | `Vol` (`numero` unique, `@Version`), `BlocageVol` (TTL / expiration), `IdempotencyRecord` |
| `catalog-service` | `Sejour` (`code` unique, `@Version`), `Devis` (immuable, expiration) |

## 7. Conception UML

Les diagrammes Mermaid sont dans `docs/uml/` :

1. Cas d'utilisation — [01-cas-utilisation.md](../uml/01-cas-utilisation.md)
2. Architecture globale — [02-architecture-globale.md](../uml/02-architecture-globale.md)
3. Composants — [03-composants.md](../uml/03-composants.md)
4. Déploiement — [04-deploiement.md](../uml/04-deploiement.md)
5. Classes — [05-classes.md](../uml/05-classes.md)
6. Séquences (CRUD & Saga) — [06-sequences-crud.md](../uml/06-sequences-crud.md)

## 8. Implémentation (points clés V2)

- **Saga orchestrée (`SagaOrchestrator`)** : `hotelHold -> flightHold -> paymentAuthorize -> hotelConfirm -> flightConfirm -> paymentCapture (point de non-retour) -> CONFIRMED`. Avant capture, toute erreur ou annulation compense en ordre inverse (`payment -> flight -> hotel`). Après capture, l'annulation annule vol + hôtel puis rembourse le paiement.
- **Reprise & convergence** : `StartupRecovery` relance au démarrage les sagas restées dans un état non terminal (`PENDING`..`COMPENSATING`). Au-delà de `app.saga.compensation-max-attempts` (3), la réservation passe en `INTERVENTION_REQUISE`.
- **Résilience (`SupplierClient`)** : décorateurs `TimeLimiter -> CircuitBreaker -> Retry` ; en cas de timeout (`ResultatInconnuException`), seconde tentative Resilience4j puis, si le résultat reste inconnu, vérification par référence (`GET`) sans retry puis rejeu avec la même `Idempotency-Key`.
- **Erreurs RFC 9457 (`ProblemDetail`)** : `GlobalExceptionHandler` retourne `application/problem+json` avec `timestamp`, `path`, `correlationId` et `details` (validation), sans jamais exposer `ex.getMessage()` sur les erreurs `500`.

Exemple de réponse d'erreur RFC 9457 :

```json
{
  "type": "about:blank",
  "title": "Conflict",
  "status": 409,
  "detail": "Un compte avec le numero 'ACC-0001' existe deja",
  "instance": "/api/comptes",
  "timestamp": "2026-12-26T20:00:00+01:00",
  "path": "/api/comptes",
  "correlationId": "c8f1a2b3-..."
}
```

## 9. Tests

Couverture présente dans les dépôts de tests (`@Test` par service) :

| Service | Classes de test | Méthodes `@Test` | Périmètre |
|---|---|---|---|
| `booking-service` | 3 | 19 | `SagaStateMachineTest`, `SagaIntegrationTest` (WireMock), `SecurityIntegrationTest` |
| `catalog-service` | 3 | 21 | `DataSeederTest`, `SejourSearchIntegrationTest`, `DevisIntegrationTest` |
| `hotel-service` | 6 | 35 | CRUD (`Chambre*Test`), `BlocageIntegrationTest`, `BlocageExpirationTest`, `ServiceKeyIntegrationTest` |
| `flight-service` | 6 | 37 | CRUD (`Vol*Test`), `BlocageIntegrationTest`, `BlocageExpirationTest`, `ServiceKeyIntegrationTest` |
| `payment-service` | 5 | 34 | CRUD (`Compte*Test`), `AutorisationIntegrationTest`, `ServiceKeyIntegrationTest` |
| **Total** | **23** | **146** | Unitaires, Web (MockMvc), Intégration (H2 + WireMock) |

## 10. Exécution et déploiement

```powershell
$env:JAVA_HOME="C:\Program Files\Microsoft\jdk-21.0.11.10-hotspot"
docker compose up --build -d
```

- Swagger UI : `http://localhost:<port>/swagger-ui.html` (`8080` à `8084`)
- Healthchecks : `http://localhost:<port>/actuator/health`
- Guide de test `curl` : [demo.md](../demo.md)
- Collection Postman V1 (CRUD) : [soa-microservices-v1.postman_collection.json](../../postman/soa-microservices-v1.postman_collection.json)

## 11. Limites et perspectives

- Remplacer H2 fichier par une base SQL dédiée par service (ex. PostgreSQL) en environnement multi-instances.
- Introduire un broker d'événements (Kafka/RabbitMQ) pour découpler la notification asynchrone.
- Ajouter une API Gateway centralisée et un fournisseur d'identité JWT/OAuth2.

## 12. Annexes

- README racine : [README.md](../../README.md)
- READMEs par service : [booking-service](../../booking-service/README.md), [payment-service](../../payment-service/README.md), [hotel-service](../../hotel-service/README.md), [flight-service](../../flight-service/README.md), [catalog-service](../../catalog-service/README.md)
- Diagrammes UML : `docs/uml/`
