# Diagramme de cas d'utilisation

## Acteurs

- **Client** : consulte le catalogue et les devis (`catalog-service`), puis crée, suit, modifie ou annule ses réservations (`booking-service`, authentifié en HTTP Basic).
- **Administrateur / Outil de démo** : gère les ressources de base (`Compte`, `Chambre`, `Vol`) et pilote la simulation de pannes (`/api/admin/simulation` en profil `demo`), avec l'en-tête `X-Service-Key`.
- **`booking-service` (Orchestrateur Saga)** : appelle les API fournisseurs (`hotel`, `flight`, `payment`) avec `X-Service-Key` et `Idempotency-Key`.

## Diagramme (Mermaid)

```mermaid
flowchart LR
    CL(["Client (Basic Auth)"])
    AD(["Admin / Démo (X-Service-Key)"])
    BK(["booking-service (Saga)"])

    subgraph CAT["Catalog Service :8084"]
        C1["Rechercher / consulter les séjours"]
        C2["Créer / consulter un devis"]
    end

    subgraph BOOK["Booking Service :8080"]
        B1["Créer une réservation (202)"]
        B2["Consulter état et historique"]
        B3["Modifier avant engagement (PATCH)"]
        B4["Annuler / reprendre une réservation"]
    end

    subgraph SUP["Fournisseurs :8081 / :8082 / :8083"]
        S1["CRUD Comptes / Chambres / Vols"]
        S2["Blocages hôtel & vol (hold/confirm/cancel)"]
        S3["Paiements (authorize/capture/cancel/refund)"]
        S4["Simuler des pannes (profil demo)"]
    end

    CL --> C1 & C2 & B1 & B2 & B3 & B4
    AD --> S1 & S4
    BK --> S2 & S3
```

## Correspondance cas d'utilisation → implémentation

| Cas d'utilisation | Service | Endpoint | Méthode | Code nominal |
|---|---|---|---|---|
| Rechercher les séjours | `catalog` | `/api/sejours` | `GET` | `200` |
| Consulter un séjour | `catalog` | `/api/sejours/{id}` | `GET` | `200` |
| Créer / consulter un devis | `catalog` | `/api/sejours/{id}/devis`, `/api/devis/{id}` | `POST` / `GET` | `200` |
| Créer une réservation (Saga) | `booking` | `/api/reservations` | `POST` | `202` |
| Consulter une réservation | `booking` | `/api/reservations/{id}` | `GET` | `200` |
| Modifier avant engagement | `booking` | `/api/reservations/{id}` | `PATCH` | `200` |
| Annuler / reprendre | `booking` | `/api/reservations/{id}/annulation`, `/reprendre` | `POST` | `200` |
| CRUD Comptes / Chambres / Vols | `payment` / `hotel` / `flight` | `/api/comptes`, `/api/chambres`, `/api/vols` | `POST/GET/PUT/DELETE` | `201/200/204` |
| Blocages hôtel / vol | `hotel` / `flight` | `/api/hotel/blocages`, `/api/vol/blocages` | `POST` / `GET` | `201` / `200` |
| Autorisations paiement | `payment` | `/api/paiements/autorisations` | `POST` / `GET` | `201` / `200` |
| Simulation de pannes (`demo`) | `hotel` / `flight` / `payment` | `/api/admin/simulation`, `/reset` | `POST` | `200` |

Les erreurs de validation, règles métier, conflits, sécurité et indisponibilités sont converties par `@RestControllerAdvice` au format RFC 9457 `ProblemDetail` (`400`, `401`, `404`, `409`, `422`, `503`, `500`).
