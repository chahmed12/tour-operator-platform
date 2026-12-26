# Diagramme d'architecture globale

## Vue d'ensemble

Cinq microservices **indépendants** (V2 Tour Operator), chacun avec sa propre base H2 fichier et son propre port.
`booking-service` orchestre `hotel-service`, `flight-service` et `payment-service` via REST sécurisé par `X-Service-Key` et résilient via Resilience4j.

```mermaid
flowchart TB
    C["Client REST - Postman / Swagger UI / curl"]

    subgraph CAT["catalog-service :8084"]
        C4["SejourController"] --> S4["SejourService / DevisService"]
        S4 --> R4["SejourRepository / DevisRepository"]
        R4 --> E4[("H2 fichier : catalogdb")]
    end

    subgraph BOOK["booking-service :8080 (Basic Auth)"]
        B0["ReservationController"] --> SB["SagaOrchestrator + SupplierClient"]
        SB --> RB["ReservationRepository / SagaEventRepository"]
        RB --> EB[("H2 fichier : bookingdb")]
    end

    subgraph PAY["payment-service :8081 (X-Service-Key)"]
        C1["CompteController / AutorisationController"] --> S1["CompteService / AutorisationOrchestrator"]
        S1 --> R1["CompteRepository / AutorisationRepository"]
        R1 --> E1[("H2 fichier : paymentdb")]
    end

    subgraph HOT["hotel-service :8082 (X-Service-Key)"]
        C2["ChambreController / BlocageController"] --> S2["ChambreService / BlocageOrchestrator"]
        S2 --> R2["ChambreRepository / BlocageHotelRepository"]
        R2 --> E2[("H2 fichier : hoteldb")]
    end

    subgraph FLY["flight-service :8083 (X-Service-Key)"]
        C3["VolController / BlocageController"] --> S3["VolService / BlocageOrchestrator"]
        S3 --> R3["VolRepository / BlocageVolRepository"]
        R3 --> E3[("H2 fichier : flightdb")]
    end

    C -->|"HTTP/JSON"| C4
    C -->|"HTTP Basic"| B0
    SB -->|"REST + X-Service-Key"| C1
    SB -->|"REST + X-Service-Key"| C2
    SB -->|"REST + X-Service-Key"| C3
```

## Architecture en couches (commune aux 5 services)

```text
Client REST / Orchestrateur
    |
    v
Filtres HTTP (CorrelationIdFilter, SecurityConfig / ServiceKeyFilter)
    |
    v
Controller  (HTTP, DTO, @Valid, Idempotency-Key, codes de statut)
    |
    v
Service / Orchestrator (règles métier, transactions, Saga, idempotence)
    |
    v
Repository  (Spring Data JPA, requêtes dérivées et atomiques)
    |
    v
Entity      (mapping JPA / Hibernate, @Version)
    |
    v
H2 Database (mode fichier ./data/*db, une base par service)
```

## Principes appliqués

| Principe | Mise en œuvre |
|---|---|
| Autonomie des services | 5 projets Maven, 5 JVM, 5 bases H2 fichier, 5 ports |
| Faible couplage | Aucun accès base croisé ; communication uniquement via contrats REST |
| Tolérance aux pannes | Saga persistée, compensation, `TimeLimiter -> CircuitBreaker -> Retry` |
| Séparation des responsabilités | Filter / Controller / Service / Repository / Entity / DTO |
| Injection de dépendances | Par constructeur (pas de `@Autowired` sur champ) |
| Contrat d'erreur unique | RFC 9457 `ProblemDetail` via `@RestControllerAdvice` |

## Lien avec le code

- `booking-service/src/main/java/com/demo/booking/**`
- `catalog-service/src/main/java/com/demo/catalog/**`
- `payment-service/src/main/java/com/demo/payment/**`
- `hotel-service/src/main/java/com/demo/hotel/**`
- `flight-service/src/main/java/com/demo/flight/**`
- Ports et bases : `src/main/resources/application.properties` de chaque service.
