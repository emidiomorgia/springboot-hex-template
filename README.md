# springboot-hex-template

Template di architettura esagonale con Spring Boot, PostgreSQL, MongoDB e Kafka. È il porting di
[quarkus-hex-template](https://github.com/emidiomorgia/quarkus-hex-template): stessi package, stesse API e stessi topic.

## Stato del porting

- [x] Base del progetto e Product bloccante (REST, PostgreSQL, Kafka)
- [x] Supplier su MongoDB, Category insights, sezione DDD + CQS
- [ ] Stack reattivo (WebFlux, Spring Data R2DBC)
- [ ] Frontend, immagini Docker e documentazione completa

## Come avviare

Prerequisiti: JDK 25, Maven 3.9+, Docker con Compose v2.

```bash
# dipendenze di runtime: --wait attende che i container siano healthy
docker compose -f docker-compose.dev-runtime.yml up -d --wait

cd src/backend
mvn spring-boot:run
```

| Servizio          | URL / porta                                             |
|-------------------|---------------------------------------------------------|
| Backend           | http://localhost:8080 (Swagger UI: `/swagger-ui.html`)  |
| Redpanda Console  | http://localhost:8081                                   |
| PostgreSQL        | localhost:5432 (catalog/catalog)                        |
| MongoDB           | localhost:27017                                         |
| Kafka             | localhost:9092                                          |

Senza compose: `mvn spring-boot:test-run` avvia l'applicazione con container propri, che si fermano insieme a lei.

Architettura, API e test: [src/backend/README.md](src/backend/README.md).
