# Guide de démonstration V2

Ce guide présente les commandes `curl` permettant de tester le flux complet Tour Operator sur les 5 services démarrés (`docker compose up --build` ou `mvn spring-boot:run`).

## Prérequis (données fournisseurs)

En plus du catalogue pré-rempli (`catalog-service` insère 5 séjours au démarrage), créer un compte bancaire, une chambre et un vol avec la clé inter-services `X-Service-Key: dev-service-key` :

```bash
# 1. Créer un compte dans payment-service (:8081)
curl -X POST http://localhost:8081/api/comptes \
  -H "Content-Type: application/json" \
  -H "X-Service-Key: dev-service-key" \
  -d '{"numero":"ACC-0001","solde":5000.00}'

# 2. Créer une chambre dans hotel-service (:8082)
curl -X POST http://localhost:8082/api/chambres \
  -H "Content-Type: application/json" \
  -H "X-Service-Key: dev-service-key" \
  -d '{"type":"Double","capacite":2,"nombreDisponible":10}'

# 3. Créer un vol dans flight-service (:8083)
curl -X POST http://localhost:8083/api/vols \
  -H "Content-Type: application/json" \
  -H "X-Service-Key: dev-service-key" \
  -d '{"numero":"AF-1234","nombreSiegesDisponibles":50}'
```

## 1. Catalogue & devis (`catalog-service` :8084)

```bash
# Lister les séjours (filtres optionnels : destination, dateDebut, voyageurs, page, size)
curl "http://localhost:8084/api/sejours?destination=Atar&voyageurs=2"

# Générer un devis pour le séjour 1
curl -X POST http://localhost:8084/api/sejours/1/devis \
  -H "Content-Type: application/json" \
  -d '{"dateDebut":"2026-07-10","dateFin":"2026-07-14","voyageurs":2,"nombreChambres":1}'
```

## 2. Réservation nominale (`booking-service` :8080)

Authentification Basic requise (`client-1:client-dev` ou `client-2:client2-dev`) et en-tête `Idempotency-Key` obligatoire :

```bash
# Créer la réservation (retourne 202 Accepted + Location)
curl -i -u client-1:client-dev -X POST http://localhost:8080/api/reservations \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: idem-res-001" \
  -d '{
    "id": "11111111-1111-1111-1111-111111111111",
    "destination": "Nouakchott",
    "sejourId": "1",
    "dateDebut": "2026-07-10",
    "dateFin": "2026-07-14",
    "voyageurs": 2,
    "chambreId": 1,
    "volId": 1,
    "nombreChambres": 1,
    "compteNumero": "ACC-0001",
    "montantHotel": 260.00,
    "montantVol": 760.00
  }'

# Suivre l'avancement et l'historique SagaEvent
curl -u client-1:client-dev http://localhost:8080/api/reservations/11111111-1111-1111-1111-111111111111
```

## 3. Idempotence & cloisonnement client

```bash
# Rejeu avec la même clé et le même corps -> retourne la même réponse 202 mise en cache
# Rejeu avec la même clé mais un corps différent -> 422 Unprocessable Entity (ProblemDetail)

# Accès par un autre client -> 404 Not Found
curl -i -u client-2:client2-dev http://localhost:8080/api/reservations/11111111-1111-1111-1111-111111111111
```

## 4. Annulation d'une réservation

```bash
curl -u client-1:client-dev -X POST http://localhost:8080/api/reservations/11111111-1111-1111-1111-111111111111/annulation \
  -H "Idempotency-Key: idem-cancel-001"
```

## 5. Simulation de pannes (profil `demo` actif)

Sur `hotel-service` (`8082`), `flight-service` (`8083`) ou `payment-service` (`8081`), lorsque le profil Spring `demo` est activé (`SPRING_PROFILES_ACTIVE=demo`) :

```bash
# Activer un refus, une lenteur, une indisponibilité ou une réponse perdue
# Modes valides : NORMAL, REFUS, LENT, INDISPONIBLE, REPONSE_PERDUE
curl -X POST http://localhost:8081/api/admin/simulation \
  -H "Content-Type: application/json" \
  -H "X-Service-Key: dev-service-key" \
  -d '{"mode":"REFUS","latenceMs":3000}'

# Réinitialiser
curl -X POST http://localhost:8081/api/admin/simulation/reset \
  -H "X-Service-Key: dev-service-key"
```

## 6. CRUD V1 (Postman)

La collection Postman V1 [soa-microservices-v1.postman_collection.json](../postman/soa-microservices-v1.postman_collection.json) couvre les opérations CRUD de base sur `comptes`, `chambres` et `vols` (pensez à ajouter l'en-tête `X-Service-Key: dev-service-key` en V2).
