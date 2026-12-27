# Architecture — soa-microservices-v1 (V2 Tour Operator)

Ce document synthétise les choix d'architecture de la plateforme V2. Les diagrammes détaillés sont dans `docs/uml/`.

## 1. Style architectural

- **Microservices REST** : 5 services autonomes organisés par domaine métier (`booking`, `payment`, `hotel`, `flight`, `catalog`).
- **Orchestration Saga** : `booking-service` coordonne la réservation de séjour auprès de `hotel-service`, `flight-service` et `payment-service` via des appels REST idempotents.
- **Docker Compose** : orchestration des 5 conteneurs avec healthchecks Actuator (`/actuator/health`) et volumes H2 persistants (`./data/*db` montés sur `/app/data`).
- **Architecture en couches** dans chaque service :
  `Controller -> Service / Orchestrator -> Repository -> Entity -> H2 (fichier)`.
- **Monorepo** : les 5 services cohabitent dans un seul dépôt tout en restant des projets Maven indépendants (5 JAR, 5 JVM, 5 ports, 5 bases H2 distinctes).

## 2. Découpage en microservices

| Service | Port | Base H2 (fichier) | Responsabilité |
|---|---|---|---|
| `booking-service` | `8080` | `jdbc:h2:file:./data/bookingdb` | Réservations, machine à états Saga, résilience (Resilience4j), reprise au démarrage |
| `payment-service` | `8081` | `jdbc:h2:file:./data/paymentdb` | Comptes bancaires, autorisations, captures, annulations et remboursements |
| `hotel-service` | `8082` | `jdbc:h2:file:./data/hoteldb` | Chambres, blocages temporaires avec TTL, confirmation et annulation |
| `flight-service` | `8083` | `jdbc:h2:file:./data/flightdb` | Vols, blocages de sièges avec TTL, confirmation et annulation |
| `catalog-service` | `8084` | `jdbc:h2:file:./data/catalogdb` | Catalogue de séjours (`Sejour`) et génération de devis (`Devis`) |

> **SOA vs microservices** : la SOA promeut des services faiblement couplés et à forte cohésion ; les microservices en sont une déclinaison fine-grained avec base de données dédiée et déploiement indépendant.

## 3. Décisions structurantes

| Décision | Choix | Justification |
|---|---|---|
| Persistance | **H2 en mode fichier** (`./data/*db`) | Zéro installation, persistance entre redémarrages et dans les volumes Docker |
| Console H2 | **Désactivée** (`spring.h2.console.enabled=false`) | Durcissement sécurité |
| ORM | Spring Data JPA + Hibernate (`open-in-view=false`) | Standard Spring Boot, mapping contrôlé |
| Concurrence | `@Version` + requêtes atomiques (`reserve`/`credit`/décrémentation) | Prévention des pertes de mise à jour et soldes/stocks négatifs |
| DTO | **Request + Response séparés** | Contrat clair, entité JPA jamais exposée |
| Mapping | Manuel (dans le service / DTO) | Transparence totale, sans Lombok |
| Validation | Jakarta Validation (`@Valid`) | Rejet en `400 Bad Request` avant d'entrer dans la logique métier |
| Erreurs | `@RestControllerAdvice` + **RFC 9457 `ProblemDetail`** | Format standard `application/problem+json` avec `timestamp`, `path`, `correlationId`, `details` |
| Idempotence | Table `idempotency_record` + `Idempotency-Key` | Réponse rejouée à l'identique, `422` si corps différent, `409` si concurrent |
| Résilience | Resilience4j (`TimeLimiter -> CircuitBreaker -> Retry`) | Tolérance aux timeouts, pannes transitoires et réponses perdues |
| Sécurité | Basic Auth clients (`booking`) + `X-Service-Key` (`hotel`/`flight`/`payment`) | Cloisonnement des réservations par client et protection des API fournisseurs |
| Traçabilité | Filtre `CorrelationIdFilter` + MDC | Propagation de `X-Correlation-Id` dans les appels et les logs |

## 4. Contrats et codes HTTP

| Situation | Code |
|---|---|
| Lecture / mise à jour / action synchrone réussie | `200 OK` |
| Création synchrone réussie (CRUD / blocage / autorisation) | `201 Created` (+ `Location` sur CRUD) |
| Réservation acceptée pour exécution asynchrone (Saga) | `202 Accepted` (+ `Location`) |
| Suppression réussie | `204 No Content` |
| Données ou en-têtes invalides | `400 Bad Request` |
| Authentification ou `X-Service-Key` absente / invalide | `401 Unauthorized` |
| Ressource absente (ou appartenant à un autre client sur `booking`) | `404 Not Found` |
| Doublon métier, verrouillage optimiste, requête concurrente, stock insuffisant ou blocage expiré (hôtel/vol) | `409 Conflict` |
| Règle métier rejetée (solde insuffisant, transition interdite, refus fournisseur, corps idempotence différent) | `422 Unprocessable Entity` |
| Fournisseur indisponible / résultat inconnu | `503 Service Unavailable` |
| Erreur interne non gérée (message générique sans fuite de stack) | `500 Internal Server Error` |

## 5. Documentation associée

- Patterns V2 : [patterns.md](../patterns.md)
- Guide de démonstration : [demo.md](../demo.md)
- UML cas d'utilisation : [01-cas-utilisation.md](../uml/01-cas-utilisation.md)
- Architecture globale : [02-architecture-globale.md](../uml/02-architecture-globale.md)
- Composants : [03-composants.md](../uml/03-composants.md)
- Déploiement : [04-deploiement.md](../uml/04-deploiement.md)
- Classes : [05-classes.md](../uml/05-classes.md)
- Séquences : [06-sequences-crud.md](../uml/06-sequences-crud.md)
- Tests API V1 : [soa-microservices-v1.postman_collection.json](../../postman/soa-microservices-v1.postman_collection.json)
