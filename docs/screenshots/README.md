# Captures et preuves

Répertoire destiné aux captures d'écran pour la soutenance (aucune image générée automatiquement dans le dépôt ; à capturer localement une fois les 5 services démarrés) :

- `swagger-booking.png` : Swagger UI `booking-service` (`http://localhost:8080/swagger-ui.html`)
- `swagger-payment.png` : Swagger UI `payment-service` (`http://localhost:8081/swagger-ui.html`)
- `postman-collection.png` : exécution de la collection Postman
- `health-checks.png` : `/actuator/health` des 5 services
- `saga-success.png` : log / réponse `GET /api/reservations/{id}` d'une saga réussie (`CONFIRMED`)
- `saga-failure.png` : log / réponse `GET /api/reservations/{id}` d'une saga compensée (`CANCELLED`)
- `docker-compose-ps.png` : sortie de `docker compose ps`
