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
| `409 Conflict` | Conflit avec l'état courant | Doublon `numero` (`Compte`/`Vol`), verrou optimiste, requête idempotente en cours ; **hôtel/vol** : stock insuffisant, blocage expiré, blocage déjà existant pour la réservation |
| `422 Unprocessable Entity` | Règle métier rejetée | Transition interdite, refus fournisseur (simulation `REFUS`), `Idempotency-Key` avec corps différent ; **paiement** : solde insuffisant, autorisation déjà existante |
| `405 Method Not Allowed` | Méthode non supportée | Méthode HTTP non prévue sur la ressource |
| `415 Unsupported Media Type` | Format refusé | `Content-Type` non supporté |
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

- **Avant `PAYMENT_CAPTURED`** : les étapes dont le succès a été enregistré sont compensées en ordre inverse (`payment -> flight -> hotel`).
- **Après `PAYMENT_CAPTURED` (point de non-retour)** : aucune compensation automatique à l'aveugle n'est exécutée ; en cas d'annulation client, le système annule vol + hôtel puis rembourse le paiement (`remboursement`). En cas d'ambiguïté après demande de capture, la réservation bascule en `INTERVENTION_REQUISE`.

### 4.3 Tolérance aux pannes (Resilience4j) & résolution des timeouts

Dans `SupplierClient`, chaque appel vers un fournisseur est encapsulé selon l'ordre :

```text
TimeLimiter (interne) -> CircuitBreaker -> Retry (externe)
```

- **TimeLimiter** : `1500ms` (`hotel`, `flight`), `2s` (`payment`), `1s` (`verification`).
- **CircuitBreaker** : fenêtre glissante de `10` appels, `minimumNumberOfCalls=5`, seuil d'échec `50%`, état ouvert `10s`, `3` appels en half-open. Coupe rapidement les appels vers un fournisseur en panne.
- **Retry** : `maxAttempts=2`, `waitDuration=200ms`, backoff exponentiel `x2` + jitter (`0.5`), limité aux opérations idempotentes (toutes dotées d'une `Idempotency-Key` déterministe par étape, ex. `<reservationId>:HOTEL_HOLD`).
- **Gestion de l'incertitude réseau (`ResultatInconnuException`)** : en cas d'expiration (ex. mode `REPONSE_PERDUE` ou `LENT`), Resilience4j effectue d'abord sa seconde tentative avec la même `Idempotency-Key`. Si le résultat reste inconnu, `SagaOrchestrator` vérifie la ressource par référence (`GET` via `verify()`, **sans retry**) ; si elle est dans l'état attendu (`VERIFIE_OK`), la saga continue ; sinon l'appel est rejoué avec la même clé (`REJOUEE_OK`).

### 4.4 Garanties, convergence et cohérence éventuelle

- **Persistance durable + reprise au redémarrage** : chaque transition et événement (`SagaEvent`) est commité en base H2 fichier avant l'appel suivant. Au démarrage, `StartupRecovery` relance toutes les sagas laissées dans un état non terminal.
- **Convergence bornée** : chaque compensation est tentée au plus `app.saga.compensation-max-attempts` (`3`) fois ; en cas d'échec, l'état passe à `COMPENSATION_FAILED` puis `INTERVENTION_REQUISE` (pas de boucle infinie). La réservation attend alors un traitement manuel chez les fournisseurs. `POST /api/reservations/{id}/reprendre` relance une saga restée dans un état intermédiaire, mais pas une saga en `INTERVENTION_REQUISE`.
- **Annulation arrivée avant la demande d'origine (Tombstone)** : `POST /api/reservations/{id}/annulation` crée un marqueur `cancelRequested=true` si l'UUID n'existe pas encore, empêchant une création tardive (`422 ReservationAnnuleeAvantCreationException`).
- **Cloisonnement client & sécurité** : HTTP Basic (`client-1`, `client-2`) ; un client ne peut consulter, modifier ou annuler que ses propres réservations (`404` sinon).

### 4.5 Lecture avec le vocabulaire Saga

| Notion | Application dans le projet |
|---|---|
| Transactions locales | Chaque service valide ses données dans sa propre base ; pas de 2PC |
| Étapes compensables | Blocage hôtel, blocage vol, autorisation de paiement, puis confirmations (annulables avant la capture) |
| Transaction pivot | Capture du paiement |
| Après le pivot | Passage à `CONFIRMED` ; une annulation client suit un parcours dédié (vol, hôtel, remboursement) |
| Isolation | Non garantie globalement ; les blocages avec TTL servent de réservation sémantique du stock |
| Cohérence | Éventuelle : états intermédiaires visibles par `GET /api/reservations/{id}` |

### 4.6 Limites connues

- **Résultat resté inconnu pendant un blocage ou une autorisation** : la référence n'est enregistrée qu'après un succès, l'étape en cours n'est donc pas compensée. Un blocage hôtel/vol expire par TTL ; une autorisation de paiement, elle, n'a pas d'expiration et peut laisser des fonds réservés.
- **Rejeu de l'annulation** : sur `POST /api/reservations/{id}/annulation`, un second appel avec la même `Idempotency-Key` renvoie `409` au lieu de la première réponse.
- **`INTERVENTION_REQUISE`** : aucun endpoint ne permet actuellement d'en sortir.
- **Montants** : `booking-service` reçoit `montantHotel` et `montantVol` du client et ne les vérifie pas auprès du devis de `catalog-service`.

---

## 5. Preuves et captures d'écran

### 5.1 Exécution avec Docker Compose

Les cinq services démarrés et `healthy` :

![docker compose ps](screenshots/docker-compose-ps.png)

### 5.2 Saga nominale : réservation `CONFIRMED`

Réservation `33333333-…` : statut `CONFIRMED` et références hôtel, vol et paiement renseignées.

![Réservation confirmée](screenshots/saga-confirmed.png)

L'historique `SagaEvent` montre les blocages, l'autorisation, les confirmations puis la capture (point de non-retour). Les séquences `\u00c3\u00a9` visibles sont un effet d'encodage de l'affichage dans le terminal Windows.

![Historique : blocages et autorisation](screenshots/saga-confirmed-historique-1.png)

![Historique : confirmations et capture](screenshots/saga-confirmed-historique-2.png)

### 5.3 Saga en échec : refus du paiement et compensation

Réservation `44444444-…` avec un montant supérieur au solde : réponse initiale `202` (`PENDING`), puis statut final `CANCELLED`.

![Réservation annulée par compensation](screenshots/saga-compensation.png)

Le paiement est refusé (`422`) après les blocages hôtel et vol. La saga annule alors le vol (`COMP_FLIGHT`) puis l'hôtel (`COMP_HOTEL`). Aucune autorisation n'ayant été créée, il n'y a pas de compensation de paiement.

![Historique : refus du paiement](screenshots/saga-compensation-historique-1.png)

![Historique : compensation](screenshots/saga-compensation-historique-2.png)

### 5.4 Captures Swagger UI (`booking-service`)

Les captures ci-dessous (conservées dans [docs/screenshots/](screenshots/README.md)) montrent les endpoints de réservation, la réponse `202`, l'en-tête `X-Correlation-Id`, l'annulation et l'historique `SagaEvent`. L'exemple consulté est une réservation terminée en `CANCELLED` sans référence fournisseur ; la reprise sur un tel état terminal ne relance aucune étape.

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

### 5.5 Suites de tests automatisés

Les tests sont exécutables avec `mvn test` (`146` méthodes `@Test` au total sur les 5 services) : unitaires (Mockito) et Web (MockMvc) pour `payment`, `hotel` et `flight`, intégration (Spring Boot + H2) pour les 5 services, avec WireMock pour `booking-service`.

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
