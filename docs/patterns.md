# Patterns architecturaux V2

## 1. Orchestration Saga (`booking-service`)

Implémentée dans `SagaOrchestrator` avec persistance de chaque transition (`Reservation`) et journalisation dans `SagaEvent` :

```mermaid
sequenceDiagram
    participant B as booking-service (SagaOrchestrator)
    participant H as hotel-service
    participant F as flight-service
    participant P as payment-service

    B->>H: POST /api/hotel/blocages (hold)
    B->>F: POST /api/vol/blocages (hold)
    B->>P: POST /api/paiements/autorisations (authorize)
    B->>H: POST /api/hotel/blocages/{ref}/confirmation
    B->>F: POST /api/vol/blocages/{ref}/confirmation
    B->>P: POST /api/paiements/autorisations/{ref}/capture (point de non-retour)

    alt Échec avant capture
        B->>P: POST /api/paiements/autorisations/{ref}/annulation
        B->>F: POST /api/vol/blocages/{ref}/annulation
        B->>H: POST /api/hotel/blocages/{ref}/annulation
    else Échec ou timeout après demande de capture
        Note over B: Pas de compensation aveugle : vérification / reprise / INTERVENTION_REQUISE
    end
```

En cas d'annulation d'une réservation déjà confirmée (`captureDone = true`), `SagaOrchestrator` annule le vol et l'hôtel puis déclenche `POST /api/paiements/autorisations/{ref}/remboursement`.

## 2. Machine à états (`ReservationStatut`)

États définis dans `com.demo.booking.entity.ReservationStatut` :

- Phase de progression (avant capture) :
  `PENDING` → `HOTEL_HELD` → `FLIGHT_HELD` → `PAYMENT_AUTHORIZED` → `HOTEL_CONFIRMED` → `FLIGHT_CONFIRMED` → `PAYMENT_CAPTURED` → `CONFIRMED`
- Phase de compensation / annulation / incident :
  `CANCEL_REQUESTED`, `COMPENSATING`, `COMPENSATION_FAILED`, `INTERVENTION_REQUISE`, `CANCELLED` (terminal), `FAILED` (terminal).

`PAYMENT_CAPTURED` constitue le point de non-retour : aucune compensation automatique n'est autorisée au-delà.

## 3. Résilience et ordre Resilience4j (`SupplierClient`)

Ordre des décorateurs (de l'intérieur vers l'extérieur) :

```text
TimeLimiter (interne) -> CircuitBreaker -> Retry (externe)
```

- **TimeLimiter** : `hotel` `1500ms`, `flight` `1500ms`, `payment` `2s`, `verification` `1s`.
- **CircuitBreaker** : `slidingWindowSize=10`, `minimumNumberOfCalls=5`, `failureRateThreshold=50%`, `waitDurationInOpenState=10s`, `permittedNumberOfCallsInHalfOpenState=3`.
- **Retry** : `maxAttempts=2`, `waitDuration=200ms`, backoff exponentiel `x2` + jitter (`0.5`), appliqué uniquement aux opérations idempotentes (avec `Idempotency-Key`) ; `verify()` n'utilise pas de retry.
- En cas de timeout (`ResultatInconnuException`), Resilience4j effectue d'abord sa seconde tentative avec la même `Idempotency-Key`. Si le résultat reste inconnu, `SagaOrchestrator` vérifie l'état par référence (`GET`) puis rejoue éventuellement la requête avec la même clé.

## 4. Idempotence et concurrence

- **Idempotence** : table `idempotency_record` dans `booking`, `hotel`, `flight` et `payment` (`422` si même clé avec corps différent, `409` si requête concurrente en cours).
- **Concurrence stock/solde** : verrouillage optimiste `@Version` et requêtes JPA atomiques (décrémentation / réservation conditionnelle).

## 5. Limites assumées

- Pas de broker de messages (Kafka / RabbitMQ) : orchestration synchrone/asynchrone interne via `Executor` et état persisté en base (`StartupRecovery` au redémarrage).
- Pas d'API Gateway dédiée ni de Kubernetes.
- Une base H2 fichier par microservice (isolation logique et physique).
