# Diagrammes de classes

## 1. Modèle métier complet (5 services)

```mermaid
classDiagram
    class Sejour {
        -Long id
        -Long version
        -String code
        -String destination
        -BigDecimal prixHotelParNuit
        -BigDecimal prixVolParPersonne
        -Integer capaciteMin
        -Integer capaciteMax
        -LocalDate dateDebutDispo
        -LocalDate dateFinDispo
        -boolean disponible
    }
    class Devis {
        -String id
        -Long sejourId
        -String destination
        -LocalDate dateDebut
        -LocalDate dateFin
        -Integer voyageurs
        -Integer nombreChambres
        -BigDecimal montantHotel
        -BigDecimal montantVol
        -BigDecimal montantTotal
        -Instant creeLe
        -Instant expireLe
    }
    class Reservation {
        -String id
        -Long version
        -String clientId
        -String sejourId
        -String destination
        -LocalDate dateDebut
        -LocalDate dateFin
        -int voyageurs
        -Long chambreId
        -Long volId
        -int nombreChambres
        -String compteNumero
        -BigDecimal montantTotal
        -ReservationStatut statut
        -String hotelReference
        -String volReference
        -String paymentReference
        -boolean cancelRequested
        -boolean captureDone
    }
    class SagaEvent {
        -Long id
        -String reservationId
        -String step
        -String outcome
        -String detail
        -String correlationId
        -Instant occurredAt
    }
    class Compte {
        -Long id
        -Long version
        -String numero
        -BigDecimal solde
    }
    class Autorisation {
        -Long id
        -String reference
        -String reservationId
        -String compteNumero
        -BigDecimal montant
        -Statut statut
    }
    class Chambre {
        -Long id
        -Long version
        -String type
        -Integer capacite
        -Integer nombreDisponible
    }
    class BlocageHotel {
        -Long id
        -String reference
        -String reservationId
        -Long chambreId
        -int nombreChambres
        -BigDecimal prixTotal
        -Statut statut
        -Instant expiresAt
    }
    class Vol {
        -Long id
        -Long version
        -String numero
        -Integer nombreSiegesDisponibles
    }
    class BlocageVol {
        -Long id
        -String reference
        -String reservationId
        -Long volId
        -int nombreSieges
        -BigDecimal prixTotal
        -Statut statut
        -Instant expiresAt
    }

    Sejour "1" <-- "*" Devis : sejourId
    Reservation "1" <-- "*" SagaEvent : reservationId
    Compte "1" <-- "*" Autorisation : compteNumero
    Chambre "1" <-- "*" BlocageHotel : chambreId
    Vol "1" <-- "*" BlocageVol : volId
```

Chaque service gère également sa table `idempotency_record` (`IdempotencyRecord`) sur `booking`, `payment`, `hotel` et `flight`.

## 2. Couches applicatives (exemple : `booking-service`)

```mermaid
classDiagram
    class ReservationController {
        -ReservationRepository reservations
        -SagaEventRepository events
        -SagaOrchestrator orchestrator
        -IdempotencyHelper idem
        +create(String, ReservationRequest) ResponseEntity
        +get(String) ReservationResponse
        +patch(String, ReservationPatchRequest) ReservationResponse
        +cancel(String, String) ReservationResponse
        +resume(String) ReservationResponse
    }
    class SagaOrchestrator {
        -ReservationRepository reservations
        -SagaEventRepository events
        -SupplierClient client
        +schedule(String, String)
    }
    class SupplierClient {
        -RestClient hotel
        -RestClient flight
        -RestClient payment
        +call(String, HttpMethod, String, Object, String, String) JsonNode
        +verify(String, String, String) JsonNode
    }
    class ReservationRepository {
        <<interface>>
    }
    class SagaEventRepository {
        <<interface>>
    }

    ReservationController --> SagaOrchestrator : planifie
    ReservationController --> ReservationRepository : lit/sauve
    SagaOrchestrator --> SupplierClient : appelle fournisseurs
    SagaOrchestrator --> ReservationRepository : persiste transitions
    SagaOrchestrator --> SagaEventRepository : journalise
```

## Interprétation

- **Entity ≠ DTO** : les API exposent des DTO (`*Request`, `*Response`, `AcceptedResponse`, `PageResponse`), jamais les entités JPA. Dans les services fournisseurs, les contrôleurs ne manipulent pas les entités ; `ReservationController` (`booking`) manipule en revanche directement l'entité `Reservation`.
- **Protection concurrence** : `@Version` sur `Reservation`, `Sejour`, `Compte`, `Chambre`, `Vol` et requêtes atomiques JPQL pour la réservation de stock/solde.
- **Cloisonnement strict** : les relations inter-services (`sejourId`, `chambreId`, `volId`, `compteNumero`, `reservationId`) sont uniquement des références métier/identifiants, sans clé étrangère inter-bases.
