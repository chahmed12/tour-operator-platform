# catalog-service

Microservice **catalogue** (V2 Tour Operator) : recherche paginée de séjours et génération/consultation de devis immuables avec durée de validité.

| Caractéristique | Valeur |
|---|---|
| Domaine | Catalogue de séjours & devis |
| Entités | `Sejour`, `Devis` |
| Port | `8084` |
| Base | `jdbc:h2:file:./data/catalogdb;DB_CLOSE_ON_EXIT=FALSE` (console H2 désactivée) |
| Package | `com.demo.catalog` |
| Jeu de démo | 5 séjours insérés automatiquement si la base est vide (`app.catalog.seed-enabled=true`) |

## Architecture

```mermaid
flowchart LR
    C["Client REST"] --> Ctl["SejourController"]
    Ctl --> Svc["SejourService / DevisService"]
    Svc --> Repo["SejourRepository / DevisRepository"]
    Repo --> DB[("H2 fichier catalogdb")]
```

## Endpoints

| Méthode | URL | Description | Codes |
|---|---|---|---|
| `GET` | `/api/sejours` | Rechercher les séjours (`destination`, `dateDebut`, `voyageurs`, `page`, `size`) | `200`, `400` |
| `GET` | `/api/sejours/{id}` | Consulter un séjour par id | `200`, `404` |
| `POST` | `/api/sejours/{id}/devis` | Calculer et persister un devis | `200`, `400`, `404`, `422` |
| `GET` | `/api/devis/{id}` | Consulter un devis par UUID | `200`, `404` |
| `GET` | `/actuator/health` | Sonde de santé | `200` |

## Exemple — Générer un devis

```http
POST /api/sejours/1/devis
Content-Type: application/json

{
  "dateDebut": "2026-07-10",
  "dateFin": "2026-07-14",
  "voyageurs": 2,
  "nombreChambres": 1
}
```

## Démarrage

```powershell
$env:JAVA_HOME="C:\Program Files\Microsoft\jdk-21.0.11.10-hotspot"
mvn spring-boot:run
# Swagger : http://localhost:8084/swagger-ui.html
# Health  : http://localhost:8084/actuator/health
```

Variables d'environnement configurables : `CATALOG_DB_PASSWORD`, `DEVIS_VALIDITE_HEURES` (défaut `24`), `DEMO_CHAMBRE_ID` (défaut `1`), `DEMO_VOL_ID` (défaut `1`), `CATALOG_SEED_ENABLED` (défaut `true`).

## Tests

```powershell
mvn test
```

| Classe de test | Type | `@Test` |
|---|---|---|
| `DataSeederTest` | Intégration (chargement initial) | 1 |
| `SejourSearchIntegrationTest` | Intégration (recherche & pagination) | 9 |
| `DevisIntegrationTest` | Intégration (calcul, persistance & validation devis) | 11 |
| **Total** | | **21** |

## Voir aussi

- [README racine](../README.md)
- [Architecture](../docs/architecture/architecture.md)
- [Guide de démonstration](../docs/demo.md)
