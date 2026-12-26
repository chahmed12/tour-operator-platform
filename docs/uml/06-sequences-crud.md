# Diagrammes de séquence — Saga & opérations CRUD

## 1. Parcours complet V2 : Saga de réservation (`booking-service`)

```mermaid
sequenceDiagram
    actor U as Client (Basic Auth)
    participant B as ReservationController
    participant O as SagaOrchestrator
    participant H as hotel-service
    participant F as flight-service
    participant P as payment-service

    U->>B: POST /api/reservations (Idempotency-Key)
    B->>B: Validation + IdempotencyHelper.claim()
    B->>B: Sauve Reservation (PENDING)
    B->>O: schedule(reservationId, correlationId)
    B-->>U: 202 Accepted + Location

    O->>H: POST /api/hotel/blocages (hold)
    H-->>O: 201 BLOQUE (HOT-id)
    O->>F: POST /api/vol/blocages (hold)
    F-->>O: 201 BLOQUE (VOL-id)
    O->>P: POST /api/paiements/autorisations (authorize)
    P-->>O: 201 AUTORISE (AUT-id)

    O->>H: POST /api/hotel/blocages/HOT-id/confirmation
    H-->>O: 200 CONFIRME
    O->>F: POST /api/vol/blocages/VOL-id/confirmation
    F-->>O: 200 CONFIRME
    O->>P: POST /api/paiements/autorisations/AUT-id/capture
    alt Capture réussie
        P-->>O: 200 CAPTURE
        O->>O: Statut -> PAYMENT_CAPTURED -> CONFIRMED
    else Échec avant capture
        O->>P: POST /api/paiements/autorisations/AUT-id/annulation
        O->>F: POST /api/vol/blocages/VOL-id/annulation
        O->>H: POST /api/hotel/blocages/HOT-id/annulation
        O->>O: Statut -> CANCELLED (ou INTERVENTION_REQUISE si échec retries)
    end
```

## 2. Gestion d'un timeout (`ResultatInconnuException`)

```mermaid
sequenceDiagram
    participant O as SagaOrchestrator
    participant SC as SupplierClient
    participant S as Fournisseur (hotel/flight/payment)

    O->>SC: call(instance, POST, path, body, idemKey)
    SC->>S: Requête HTTP (TimeLimiter -> CircuitBreaker -> Retry)
    S--xSC: Timeout (ex. mode REPONSE_PERDUE ou LENT)
    SC-->>O: ResultatInconnuException
    O->>SC: verify(instance, GET path/{ref}) [sans retry]
    alt Ressource trouvée dans l'état attendu
        SC-->>O: 200 (état déjà commité)
        O->>O: Etape résolue (VERIFIE_OK)
    else Absente (404) ou non résolue
        O->>SC: Rejeu call(...) avec la même Idempotency-Key
        SC-->>O: Réponse idempotente (REJOUEE_OK)
    end
```

## 3. Opérations CRUD V1 (exemple : `payment-service` `/api/comptes`)

Les contrôleurs CRUD de base (`CompteController`, `ChambreController`, `VolController`) restent disponibles (protégés par `X-Service-Key` en V2) :

```mermaid
sequenceDiagram
    actor U as Client / Admin
    participant F as ServiceKeyFilter
    participant C as CompteController
    participant S as CompteService
    participant R as CompteRepository

    U->>F: POST /api/comptes (X-Service-Key)
    alt Clé absente ou invalide
        F-->>U: 401 Unauthorized (ProblemDetail)
    else Clé valide
        F->>C: forward
        C->>C: @Valid CompteRequest
        C->>S: create(request)
        S->>R: existsByNumero(numero)
        alt Doublon
            S-->>C: DuplicateResourceException
            C-->>U: 409 Conflict (ProblemDetail)
        else Libre
            S->>R: save(compte)
            S-->>C: CompteResponse
            C-->>U: 201 Created + Location
        end
    end
```

## Gestion centralisée des erreurs (RFC 9457 `ProblemDetail`)

Toutes les exceptions sont interceptées par `GlobalExceptionHandler` (`@RestControllerAdvice`) qui produit un corps `application/problem+json` :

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
