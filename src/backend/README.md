# catalog-hex-basic

Spring Boot 4.2 · Java 25 · Maven · PostgreSQL · Flyway · Kafka · springdoc-openapi · Actuator · MapStruct · Lombok

## Struttura

```
src/main/java/com/example/catalog
├── CatalogApplication.java
├── domain                          # modello ed eccezioni, nessuna dipendenza da framework
├── application
│   ├── port/in, port/out           # driving port (use case) e driven port (repository, eventi)
│   ├── command, query, dto         # contratto dell'application layer
│   ├── pagination, mapper
│   ├── service, handler            # implementano le driving port; solo @Service e @Transactional
├── adapter
│   ├── in/rest                     # controller, request, response, mapper, gestione degli errori
│   ├── in/messaging/kafka          # @KafkaListener: valida, mappa, chiama la port
│   ├── in/health                   # readiness verso Kafka
│   ├── out/messaging/kafka         # invio degli eventi dopo il commit
│   └── out/persistence/jpa         # Spring Data JPA: entity, repository tecnico, mapper
└── config                          # Clock, CORS, OpenAPI, gestione degli errori Kafka
```

## API

| Metodo | Path                      | Esiti                          |
|--------|---------------------------|--------------------------------|
| GET    | /api/v1/products?name=&category=&minPrice=&maxPrice=&active=&page=&size=&sort=&direction= | 200 / 400 |
| GET    | /api/v1/products/{id}     | 200 / 400 / 404                |
| POST   | /api/v1/products          | 201 + Location / 400 / 409     |
| PUT    | /api/v1/products/{id}     | 200 / 400 / 404 / 409          |
| PATCH  | /api/v1/products/{id}     | 200 / 400 / 404 / 409          |
| DELETE | /api/v1/products/{id}     | 204 / 400 / 404                |
| GET    | /actuator/health, /actuator/health/liveness, /actuator/health/readiness | 200 / 503 |
| GET    | /v3/api-docs, /swagger-ui.html | 200                       |

## Kafka

| Topic                         | Direzione | Chiave | Valore                                    |
|-------------------------------|-----------|--------|-------------------------------------------|
| `pim.product-imported.v1`     | ingresso  | SKU    | `ProductImportedMessage` (JSON)           |
| `pim.product-imported.v1.dlq` | uscita    | SKU    | messaggi scartati + header `kafka_dlt-*`  |
| `catalog.product-created.v1`  | uscita    | SKU    | `ProductCreatedMessage` (JSON)            |

- **Idempotenza**: uno SKU già presente viene scartato senza errore, quindi una riconsegna non crea duplicati.
- **Messaggi non validi**: vanno subito in DLQ, con i byte originali, e il consumo prosegue.
- **Invio dopo il commit**: un rollback non emette nulla.
- **Nessun outbox**: se il broker non è raggiungibile dopo il commit l'evento si perde e resta il log d'errore. In quel
  caso la richiesta HTTP attende fino a `max.block.ms` (5 secondi) e poi risponde comunque con successo.

## Differenze rispetto alla versione Quarkus

| Aspetto                | Quarkus                               | Spring Boot                                             |
|------------------------|---------------------------------------|---------------------------------------------------------|
| Controller             | `ProductResource` (JAX-RS)            | `ProductController` (Spring MVC)                        |
| Ricerca                | HQL con Panache                       | `Specification` di Spring Data JPA                      |
| Dopo il commit         | `Synchronization` JTA                 | `TransactionSynchronization`                            |
| Health                 | `/q/health/...`, elenco `checks`      | `/actuator/health/...`, mappa `components`              |
| OpenAPI                | `/q/openapi`, `/q/swagger-ui`         | `/v3/api-docs`, `/swagger-ui.html`                      |
| Errori di validazione  | `violations[].field` = `create.request.sku` | `violations[].field` = `sku`                      |
| Header della DLQ       | `dead-letter-*`                       | `kafka_dlt-*`                                           |
| Container in sviluppo  | Dev Services                          | `mvn spring-boot:test-run` (Testcontainers)             |

## Configurazione

`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `KAFKA_BOOTSTRAP_SERVERS`, `CORS_ORIGINS` (lista separata da virgole).
I default puntano ai container di `docker-compose.dev-runtime.yml`.

## Test

```bash
mvn test -Punit              # solo unit test, senza Docker
mvn test -Dgroups=database   # solo adapter di persistenza, su PostgreSQL
mvn test                     # tutto: unit + persistenza + e2e
```

- **Unit**: application service con fake in memoria; adapter con mock Mockito.
- **Persistenza**: `@DataJpaTest` su PostgreSQL reale, con lo schema di Flyway.
- **E2E** (`e2e/`): applicazione completa, HTTP reale, PostgreSQL e Kafka in container.
