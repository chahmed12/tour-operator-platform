# SOA Microservices V2 — Tour Operator

Plateforme de réservation de séjours en architecture microservices REST (V2 Tour Operator), composée de 5 services Spring Boot autonomes orchestrés par saga.

> **Livrable complet (Membres, OpenAPI, Bonnes pratiques API, Patterns SOA/Saga, Captures & Procédure)** : [docs/LIVRABLE.md](docs/LIVRABLE.md)

## Membres du groupe

- Cheikh Ahmed Zenvour
- Anwar Ben Brahim
- Yessine Adil

## Dépôt Git

`https://github.com/chahmed12/tour-operator-platform.git` (branche `main`)

## Services, ports et spécifications OpenAPI

| Service | Port | Base H2 (fichier) | Rôle principal | OpenAPI | README |
|---|---|---|---|---|---|
| `booking-service` | `8080` | `./data/bookingdb` | Orchestrateur de réservations (Saga, Resilience4j, Basic Auth) | [YAML](docs/api/booking-service.yaml) | [README](booking-service/README.md) |
| `payment-service` | `8081` | `./data/paymentdb` | Comptes bancaires + autorisations / captures / remboursements | [YAML](docs/api/payment-service.yaml) | [README](payment-service/README.md) |
| `hotel-service` | `8082` | `./data/hoteldb` | Chambres + blocages hôteliers avec expiration | [YAML](docs/api/hotel-service.yaml) | [README](hotel-service/README.md) |
| `flight-service` | `8083` | `./data/flightdb` | Vols + blocages aériens avec expiration | [YAML](docs/api/flight-service.yaml) | [README](flight-service/README.md) |
| `catalog-service` | `8084` | `./data/catalogdb` | Catalogue de séjours + calcul et persistance de devis | [YAML](docs/api/catalog-service.yaml) | [README](catalog-service/README.md) |

## Démarrage rapide

### Avec Docker Compose

```powershell
docker compose up --build
```

### En local (Maven)

```powershell
$env:JAVA_HOME="C:\Program Files\Microsoft\jdk-21.0.11.10-hotspot"
mvn spring-boot:run
```

À exécuter dans chacun des 5 répertoires de service (`http://localhost:<port>/swagger-ui.html`).

## Profils et sécurité

- **Profil `demo`** : active `/api/admin/simulation` et `/api/admin/simulation/reset` sur `hotel-service`, `flight-service` et `payment-service` (`NORMAL`, `REFUS`, `LENT`, `INDISPONIBLE`, `REPONSE_PERDUE`).
- **Authentification clients (`booking-service`)** : HTTP Basic sur `/api/reservations/**` (`client-1` / `${BOOKING_CLIENT_PASSWORD:client-dev}`, `client-2` / `${BOOKING_CLIENT2_PASSWORD:client2-dev}`).
- **Clé inter-services (`hotel`, `flight`, `payment`)** : en-tête `X-Service-Key` requis sur `/api/**` (`${SERVICE_API_KEY:dev-service-key}`).
- **Console H2** : désactivée sur tous les services (`spring.h2.console.enabled=false`).
- **Erreurs HTTP** : format RFC 9457 `ProblemDetail` (`application/problem+json`) avec `X-Correlation-Id`.

## Documentation

- [Livrable consolidé (Services Web + SOA)](docs/LIVRABLE.md)
- [Architecture](docs/architecture/architecture.md)
- [Patterns (Saga, machine à états, Resilience4j)](docs/patterns.md)
- [Guide de démonstration (`curl`)](docs/demo.md)
- [Captures et preuves](docs/screenshots/README.md)
- [Diagrammes UML](docs/uml/01-cas-utilisation.md)
- [Rapport de projet](docs/rapport/rapport.md)
- [Support de soutenance](docs/rapport/rapport-soutenance.md)
- [Collection Postman V1 (CRUD)](postman/soa-microservices-v1.postman_collection.json)
