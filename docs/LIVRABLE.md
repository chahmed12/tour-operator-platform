# Livrable Projet — Services Web & SOA (Tour Operator V2)

## 1. Identification du groupe et dépôt Git

- **Membres du groupe** :
  - Cheikh Ahmed Zenvour
  - Anwar Ben Brahim
  - Yessine Adil
- **Dépôt Git du projet** : `https://github.com/chahmed12/tour-operator-platform.git` (branche `main`)
- **Date** : 2026-12-26

---

## 2. Documentation OpenAPI & textuelle des APIs

Chaque microservice expose Swagger UI (`/swagger-ui.html`) et `/v3/api-docs`, et dispose d'une spécification OpenAPI 3.0 dans le dépôt :

| Microservice | Port | Rôle | Spécification OpenAPI | Documentation détaillée |
|---|---|---|---|---|
| `booking-service` | `8080` | Orchestrateur Saga de réservations | [booking-service.yaml](api/booking-service.yaml) | [README](../booking-service/README.md) |
| `payment-service` | `8081` | Comptes bancaires & autorisations/captures/remboursements | [payment-service.yaml](api/payment-service.yaml) | [README](../payment-service/README.md) |
| `hotel-service` | `8082` | Chambres & blocages hôteliers avec TTL | [hotel-service.yaml](api/hotel-service.yaml) | [README](../hotel-service/README.md) |
| `flight-service` | `8083` | Vols & blocages de sièges avec TTL | [flight-service.yaml](api/flight-service.yaml) | [README](../flight-service/README.md) |
| `catalog-service` | `8084` | Catalogue de séjours & devis immuables | [catalog-service.yaml](api/catalog-service.yaml) | [README](../catalog-service/README.md) |

### Résumé des endpoints par service

- **`payment-service` (`:8081`)** — protégé par `X-Service-Key` :
  - CRUD V1 : `POST /api/comptes`, `GET /api/comptes`, `GET /api/comptes/{id}`, `PUT /api/comptes/{id}`, `DELETE /api/comptes/{id}`.
  - Saga V2 : `POST /api/paiements/autorisations`, `POST /api/paiements/autorisations/{ref}/capture`, `POST /api/paiements/autorisations/{ref}/annulation`, `POST /api/paiements/autorisations/{ref}/remboursement`, `GET /api/paiements/autorisations/{ref}`.
- **`hotel-service` (`:8082`)** — protégé par `X-Service-Key` :
  - CRUD V1 : `POST /api/chambres`, `GET /api/chambres`, `GET /api/chambres/{id}`, `PUT /api/chambres/{id}`, `DELETE /api/chambres/{id}`.
  - Saga V2 : `POST /api/hotel/blocages`, `POST /api/hotel/blocages/{ref}/confirmation`, `POST /api/hotel/blocages/{ref}/annulation`, `GET /api/hotel/blocages/{ref}`, `GET /api/hotel/blocages?reservationId=...`.
- **`flight-service` (`:8083`)** — protégé par `X-Service-Key` :
  - CRUD V1 : `POST /api/vols`, `GET /api/vols`, `GET /api/vols/{id}`, `PUT /api/vols/{id}`, `DELETE /api/vols/{id}`.
  - Saga V2 : `POST /api/vol/blocages`, `POST /api/vol/blocages/{ref}/confirmation`, `POST /api/vol/blocages/{ref}/annulation`, `GET /api/vol/blocages/{ref}`, `GET /api/vol/blocages?reservationId=...`.
- **`catalog-service` (`:8084`)** :
  - `GET /api/sejours` (filtres `destination`, `dateDebut`, `voyageurs`, pagination `page`/`size`), `GET /api/sejours/{id}`, `POST /api/sejours/{id}/devis`, `GET /api/devis/{id}`.
- **`booking-service` (`:8080`)** — protégé par HTTP Basic (`client-1`, `client-2`) :
  - `POST /api/reservations` (`202` + `Location`), `GET /api/reservations/{id}`, `PATCH /api/reservations/{id}`, `POST /api/reservations/{id}/annulation`, `POST /api/reservations/{id}/reprendre`.
- **Simulation admin (profil `demo` sur `payment`, `hotel`, `flight`)** :
  - `POST /api/admin/simulation` (`NORMAL`, `REFUS`, `LENT`, `INDISPONIBLE`, `REPONSE_PERDUE`) et `POST /api/admin/simulation/reset`.

---

## 3. Services Web & APIs (`payment`, `hotel`, `flight`) — Bonnes pratiques, patterns et codes HTTP

### 3.1 Bonnes pratiques et patterns appliqués

1. **Architecture en couches stricte** : `Filter -> Controller -> Service / Orchestrator -> Repository -> Entity -> H2 (fichier)`. Les contrôleurs ne contiennent aucune logique métier et ne manipulent jamais les entités JPA directement.
2. **Séparation DTO (`*Request` / `*Response`) et validation déclarative** : Jakarta Validation (`@NotBlank`, `@NotNull`, `@Positive`, `@PositiveOrZero`, `@DecimalMin`, `@Digits`, `@Min`) vérifiée par `@Valid` dès la couche REST.
3. **Isolation des données (Database-per-Service)** : chaque microservice possède sa propre base H2 en mode fichier (`./data/paymentdb`, `./data/hoteldb`, `./data/flightdb`) ; aucune requête SQL ni clé étrangère croisée.
4. **Gestion centralisée des erreurs (RFC 9457 `ProblemDetail`)** : `@RestControllerAdvice` (`GlobalExceptionHandler`) renvoie `application/problem+json` avec `type`, `title`, `status`, `detail`, `instance`, `timestamp`, `path`, `correlationId` et `details` (erreurs de champs). Les exceptions imprévues retournent un `500` générique sans exposer `ex.getMessage()`.
5. **Contrôle de concurrence** :
   - Verrouillage optimiste `@Version` sur `Compte`, `Chambre` et `Vol`.
   - Requêtes JPQL atomiques conditionnelles pour éviter tout solde négatif ou surréservation en parallèle (`CompteRepository.reserve`/`credit`, décrémentation conditionnelle des chambres et sièges).
6. **Idempotence persistée (`Idempotency-Key`)** : table `idempotency_record` avec empreinte du corps de requête :
   - Même clé + même corps → restitution de la réponse déjà calculée sans double exécution.
   - Même clé + corps différent → rejet `422 Unprocessable Entity`.
   - Requête concurrente encore en cours → rejet `409 Conflict`.
7. **Expiration automatique des blocages (TTL)** : `HoldExpirationScheduler` libère périodiquement le stock des blocages hôtel/vol expirés (`app.provider.hold-ttl-seconds`, défaut `900s`).
8. **Sécurité et observabilité** :
   - `ServiceKeyFilter` exige l'en-tête `X-Service-Key` sur `/api/**` (comparaison en temps constant `MessageDigest.isEqual`).
   - `CorrelationIdFilter` propage `X-Correlation-Id` dans les réponses HTTP et le MDC des logs.
   - Console H2 désactivée (`spring.h2.console.enabled=false`).

### 3.2 Codes HTTP utilisés

| Code HTTP | Signification | Cas d'usage dans `payment`, `hotel`, `flight` |
|---|---|---|
| `200 OK` | Succès synchrone | `GET` liste/détail, `PUT` mise à jour, `POST` confirmation / annulation / capture / remboursement |
| `201 Created` | Création réussie | `POST /api/comptes`, `/api/chambres`, `/api/vols` (+ en-tête `Location`), `POST` blocage ou autorisation |
| `204 No Content` | Suppression réussie | `DELETE /api/comptes/{id}`, `/api/chambres/{id}`, `/api/vols/{id}` |
| `400 Bad Request` | Requête invalide | Échec `@Valid`, JSON malformé, en-tête `Idempotency-Key` manquant |
| `401 Unauthorized` | Non autorisé | En-tête `X-Service-Key` absent ou invalide (`ServiceKeyFilter`) |
| `404 Not Found` | Ressource absente | `ResourceNotFoundException` (compte, chambre, vol, blocage ou autorisation inexistant) |
| `409 Conflict` | Conflit | Doublon `numero` (`Compte`/`Vol`), `OptimisticLockingFailureException`, requête idempotente en cours |
| `422 Unprocessable Entity` | Règle métier rejetée | Solde insuffisant, stock insuffisant, blocage expiré, transition interdite, `Idempotency-Key` avec corps différent |
| `503 Service Unavailable` | Service indisponible | Panne simulée `INDISPONIBLE` |
| `500 Internal Server Error` | Erreur interne | Exception non gérée (corps générique RFC 9457 sans fuite de détail technique) |

---

## 4. Microservice de réservation de tour (`booking-service`) — Patterns SOA

`booking-service` implémente la coordination distribuée entre `hotel-service`, `flight-service` et `payment-service` sans transaction 2PC bloquante, en s'appuyant sur les patterns SOA suivants :

### 4.1 Orchestration Saga & compensation (ordre inverse)

Contrairement à une chorégraphie événementielle, `SagaOrchestrator` centralise l'état et la séquence des appels :

```mermaid
sequenceDiagram
    actor C as Client (Basic Auth)
    participant B as booking-service (SagaOrchestrator)
    participant H as hotel-service
    participant F as flight-service
    participant P as payment-service

    C->>B: POST /api/reservations (Idempotency-Key)
    B-->>C: 202 Accepted + Location (/api/reservations/{id})
    B->>H: 1. POST /api/hotel/blocages (hold)
    B->>F: 2. POST /api/vol/blocages (hold)
    B->>P: 3. POST /api/paiements/autorisations (authorize)
    B->>H: 4. POST /api/hotel/blocages/{ref}/confirmation
    B->>F: 5. POST /api/vol/blocages/{ref}/confirmation
    B->>P: 6. POST /api/paiements/autorisations/{ref}/capture [Point de non-retour]

    alt Succès complet
        B->>B: Statut -> PAYMENT_CAPTURED -> CONFIRMED
    else Échec avant capture
        B->>P: Annuler autorisation (libérer fonds)
        B->>F: Annuler blocage vol (libérer sièges)
        B->>H: Annuler blocage hôtel (libérer chambres)
        B->>B: Statut -> CANCELLED
    end
```

### 4.2 Machine à états explicite et point de non-retour (`ReservationStatut`)

```mermaid
stateDiagram-v2
    [*] --> PENDING
    PENDING --> HOTEL_HELD
    HOTEL_HELD --> FLIGHT_HELD
    FLIGHT_HELD --> PAYMENT_AUTHORIZED
    PAYMENT_AUTHORIZED --> HOTEL_CONFIRMED
    HOTEL_CONFIRMED --> FLIGHT_CONFIRMED
    FLIGHT_CONFIRMED --> PAYMENT_CAPTURED: Point de non-retour
    PAYMENT_CAPTURED --> CONFIRMED

    PENDING --> COMPENSATING
    HOTEL_HELD --> COMPENSATING
    FLIGHT_HELD --> COMPENSATING
    PAYMENT_AUTHORIZED --> COMPENSATING
    HOTEL_CONFIRMED --> COMPENSATING
    FLIGHT_CONFIRMED --> COMPENSATING

    COMPENSATING --> CANCELLED
    COMPENSATING --> COMPENSATION_FAILED
    COMPENSATION_FAILED --> INTERVENTION_REQUISE
    CONFIRMED --> CANCEL_REQUESTED: Annulation post-capture
    CANCEL_REQUESTED --> CANCELLED
    CANCEL_REQUESTED --> INTERVENTION_REQUISE
```

- **Avant `PAYMENT_CAPTURED`** : la compensation automatique en ordre inverse (`payment -> flight -> hotel`) garantit l'absence de ressources bloquées orphelines.
- **Après `PAYMENT_CAPTURED` (point de non-retour)** : aucune compensation automatique à l'aveugle n'est exécutée ; en cas d'annulation client, le système annule vol + hôtel puis rembourse le paiement (`remboursement`). En cas d'ambiguïté après demande de capture, la réservation bascule en `INTERVENTION_REQUISE`.

### 4.3 Tolérance aux pannes (Resilience4j) & résolution des timeouts

Dans `SupplierClient`, chaque appel vers un fournisseur est encapsulé selon l'ordre :

```text
TimeLimiter (interne) -> CircuitBreaker -> Retry (externe)
```

- **TimeLimiter** : `1500ms` (`hotel`, `flight`), `2s` (`payment`), `1s` (`verification`).
- **CircuitBreaker** : fenêtre glissante de `10` appels, `minimumNumberOfCalls=5`, seuil d'échec `50%`, état ouvert `10s`, `3` appels en half-open. Coupe rapidement les appels vers un fournisseur en panne.
- **Retry** : `maxAttempts=2`, `waitDuration=200ms`, backoff exponentiel `x2` + jitter (`0.5`), limité aux opérations idempotentes (toutes dotées d'une `Idempotency-Key` déterministe par étape, ex. `<reservationId>:HOTEL_HOLD`).
- **Gestion de l'incertitude réseau (`ResultatInconnuException`)** : si un appel expire (ex. mode `REPONSE_PERDUE` ou `LENT`), `SagaOrchestrator` exécute d'abord une vérification par référence (`GET` via `verify()` **sans retry**) ; si la ressource existe déjà dans l'état cible (`VERIFIE_OK`), la saga continue ; sinon elle rejoue l'appel avec exactement la même `Idempotency-Key` (`REJOUEE_OK`).

### 4.4 Garanties, convergence et cohérence éventuelle

- **Persistance durable + reprise au redémarrage** : chaque transition et événement (`SagaEvent`) est commité en base H2 fichier avant l'appel suivant. Au démarrage, `StartupRecovery` relance toutes les sagas laissées dans un état non terminal.
- **Convergence bornée** : si une compensation échoue après `app.saga.compensation-max-attempts` (`3` tentatives), l'état passe à `COMPENSATION_FAILED` puis `INTERVENTION_REQUISE` (pas de boucle infinie), et `POST /api/reservations/{id}/reprendre` permet une reprise manuelle.
- **Annulation arrivée avant la demande d'origine (Tombstone)** : `POST /api/reservations/{id}/annulation` crée un marqueur `cancelRequested=true` si l'UUID n'existe pas encore, empêchant une création tardive (`422 ReservationAnnuleeAvantCreationException`).
- **Cloisonnement client & sécurité** : HTTP Basic (`client-1`, `client-2`) ; un client ne peut consulter, modifier ou annuler que ses propres réservations (`404` sinon).

---

## 5. Preuves et captures d'écran

### 5.1 Captures d'exécution (`booking-service` Swagger UI)

Les captures ci-dessous (conservées dans [docs/screenshots/](screenshots/README.md)) prouvent le fonctionnement bout-en-bout des endpoints de réservation, l'idempotence (`Idempotency-Key`), le suivi `X-Correlation-Id`, l'annulation et l'historique `SagaEvent` :

- **Endpoints exposés dans Swagger UI** :
  ![Swagger UI booking-service](screenshots/swagger-booking-endpoints.png)
- **Création asynchrone (`202 Accepted` + `Location` + `x-correlation-id`)** :
  ![Création réservation 202](screenshots/booking-create-202.png)
- **Annulation avec `Idempotency-Key` et réponse `200 OK`** :
  ![Paramètres annulation](screenshots/booking-cancel-params.png)
  ![Réponse annulation 200](screenshots/booking-cancel-200.png)
- **Consultation de l'état final `CANCELLED` et historique `SagaEvent`** :
  ![Consultation état CANCELLED](screenshots/booking-get-cancelled-200.png)
- **Reprise manuelle (`POST /api/reservations/{id}/reprendre`)** :
  ![Reprise manuelle](screenshots/booking-resume-200.png)

### 5.2 Suites de tests automatisés

Chaque service dispose de tests unitaires (Mockito), Web (MockMvc) et d'intégration (Spring Boot + H2 + WireMock pour `booking-service`), exécutés via `mvn test` (`146` méthodes `@Test` au total sur les 5 services).

---

## 6. Procédure de mise en marche de l'ensemble des microservices

### Option A — Via Docker Compose (recommandée)

Depuis la racine du dépôt :

```powershell
docker compose up --build
```

Services exposés :
- `booking-service` : `http://localhost:8080/swagger-ui.html` (santé : `/actuator/health`)
- `payment-service` : `http://localhost:8081/swagger-ui.html`
- `hotel-service` : `http://localhost:8082/swagger-ui.html`
- `flight-service` : `http://localhost:8083/swagger-ui.html`
- `catalog-service` : `http://localhost:8084/swagger-ui.html`

Vérification de l'état des conteneurs :

```powershell
docker compose ps
curl http://localhost:8080/actuator/health
```

### Option B — En local avec Maven (Java 21)

Dans 5 terminaux (un par dossier de service) :

```powershell
$env:JAVA_HOME="C:\Program Files\Microsoft\jdk-21.0.11.10-hotspot"
mvn spring-boot:run
```

Pour activer les endpoints de simulation de pannes (`/api/admin/simulation`) sur `payment`, `hotel` et `flight` :

```powershell
mvn spring-boot:run -Dspring-boot.run.profiles=demo
```

Le scénario complet de démonstration `curl` (initialisation compte/chambre/vol, recherche catalogue + devis, réservation `202`, suivi, annulation et simulation de pannes) est détaillé dans [demo.md](demo.md).
