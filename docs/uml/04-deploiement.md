# Diagramme de déploiement

## Vue physique

Chaque microservice est un **processus Java indépendant** (JVM) exécuté dans son propre conteneur Docker (ou directement en local via Maven), embarquant un serveur **Tomcat** et une base **H2 fichier** persistée via volumes Docker. L'orchestration est définie dans `docker-compose.yml`.

```mermaid
flowchart TB
    subgraph client["Poste client"]
        PM["Postman / curl"]
        NAV["Navigateur - Swagger UI"]
    end

    subgraph host["Conteneurs Docker (docker-compose.yml)"]
        subgraph jvm0["booking-service :8080"]
            T0["Tomcat :8080"] --> H20[("H2 fichier : bookingdb")]
        end
        subgraph jvm1["payment-service :8081"]
            T1["Tomcat :8081"] --> H2A[("H2 fichier : paymentdb")]
        end
        subgraph jvm2["hotel-service :8082"]
            T2["Tomcat :8082"] --> H2B[("H2 fichier : hoteldb")]
        end
        subgraph jvm3["flight-service :8083"]
            T3["Tomcat :8083"] --> H2C[("H2 fichier : flightdb")]
        end
        subgraph jvm4["catalog-service :8084"]
            T4["Tomcat :8084"] --> H2D[("H2 fichier : catalogdb")]
        end
    end

    PM -->|"HTTP Basic"| T0
    PM -->|"HTTP + X-Service-Key"| T1 & T2 & T3
    PM -->|"HTTP/JSON"| T4
    NAV -->|"Swagger UI"| T0 & T1 & T2 & T3 & T4
    T0 -->|"REST + X-Service-Key"| T1 & T2 & T3
```

## Caractéristiques de déploiement

| Élément | Détail |
|---|---|
| Artefact | 1 JAR exécutable par service (`target/*.jar`), image Docker multi-stage par service (`Dockerfile`) |
| Serveur web | Tomcat embarqué (`spring-boot-starter-web`) |
| Processus | 1 conteneur / 1 JVM par service |
| Ports | `8080` (`booking`), `8081` (`payment`), `8082` (`hotel`), `8083` (`flight`), `8084` (`catalog`) |
| Base de données | H2 en mode fichier (`./data/*db`) monté sur volumes Docker (`*-data:/app/data`) |
| Healthchecks | `GET /actuator/health` configuré sur les 5 services ; `booking-service` attend `service_healthy` des 3 fournisseurs |
| Lancement | `docker compose up --build` ou `mvn spring-boot:run` dans chaque service |

## Conséquences

- Les données **persistent** entre deux redémarrages grâce au mode fichier H2 et aux volumes nommés `booking-data`, `payment-data`, `hotel-data`, `flight-data`, `catalog-data`.
- Chaque service conserve son isolation physique et logique : aucun partage de base de données entre conteneurs.
- Les secrets et URLs inter-services sont injectés par variables d'environnement (`SERVICE_API_KEY`, `*_DB_PASSWORD`, `HOTEL_SERVICE_URL`, `FLIGHT_SERVICE_URL`, `PAYMENT_SERVICE_URL`).
