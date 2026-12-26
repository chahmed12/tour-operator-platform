# Diagramme de composants

Les composants sont détaillés pour **booking-service** (orchestrateur V2) et **payment-service** (représentatif des services fournisseurs `hotel-service` et `flight-service`).

## 1. Composants de `booking-service`

```mermaid
flowchart TD
    subgraph security_pkg["config (filtres & sécurité)"]
        SEC["SecurityConfig + ProblemDetailAuthEntryPoint"]
        CORR["CorrelationIdFilter"]
        REC["StartupRecovery"]
    end

    subgraph controller_pkg["controller"]
        RC["ReservationController"]
    end

    subgraph service_pkg["service & common"]
        SO["SagaOrchestrator"]
        SC["SupplierClient (Resilience4j)"]
        IDEM["IdempotencyHelper"]
    end

    subgraph repository_pkg["repository"]
        RR["ReservationRepository"]
        SER["SagaEventRepository"]
        IR["IdempotencyRepository"]
    end

    subgraph exception_pkg["exception"]
        GEH["GlobalExceptionHandler (ProblemDetail)"]
    end

    SEC --> RC
    CORR --> RC
    RC --> SO
    RC --> IDEM
    SO --> SC
    SO --> RR
    SO --> SER
    IDEM --> IR
    REC --> SO
    GEH -.->|"intercepte"| RC
```

## 2. Composants de `payment-service` (idem `hotel-service` / `flight-service`)

```mermaid
flowchart TD
    subgraph filter_pkg["config (filtres & démo)"]
        CF["CorrelationIdFilter"]
        SKF["ServiceKeyFilter"]
        SIM["SimulationGuard / SimulationState"]
        OAC["OpenApiConfig"]
    end

    subgraph controller_pkg["controller"]
        CC["CompteController"]
        AC["AutorisationController"]
        SMC["SimulationController (@Profile demo)"]
    end

    subgraph service_pkg["service & common"]
        CS["CompteService"]
        AO["AutorisationOrchestrator"]
        AS["AutorisationService"]
        IDEM["IdempotencyHelper"]
    end

    subgraph repository_pkg["repository"]
        CR["CompteRepository"]
        AR["AutorisationRepository"]
        IR["IdempotencyRepository"]
    end

    subgraph exception_pkg["exception"]
        GEH["GlobalExceptionHandler (ProblemDetail)"]
    end

    SKF --> CC & AC & SMC
    CC --> CS --> CR
    AC --> AO --> AS --> AR & CR
    AO --> IDEM --> IR
    AO --> SIM
    GEH -.->|"intercepte"| CC & AC
```

## Rôle des composants clés

| Composant | Rôle |
|---|---|
| `ReservationController` / `SagaOrchestrator` | Réception asynchrone (`202`), machine à états Saga, transitions persistées et compensation |
| `SupplierClient` | Appels `RestClient` vers `hotel`, `flight`, `payment` décorés par `TimeLimiter -> CircuitBreaker -> Retry` |
| `ServiceKeyFilter` | Vérifie `X-Service-Key` sur `/api/**` des services fournisseurs (`401 ProblemDetail` sinon) |
| `IdempotencyHelper` | Verrouillage et cache des réponses par `Idempotency-Key` + hash du corps (`409` / `422`) |
| `GlobalExceptionHandler` | Conversion des exceptions vers RFC 9457 `ProblemDetail` (`application/problem+json`) |
| `SimulationController` | Injection de pannes (`NORMAL`, `REFUS`, `LENT`, `INDISPONIBLE`, `REPONSE_PERDUE`) en profil `demo` |
