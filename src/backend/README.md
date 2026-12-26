# catalog-hex-basic

Spring Boot 4.2 · Java 25 · Maven · PostgreSQL · Flyway · MongoDB · Kafka · springdoc-openapi · Actuator · MapStruct · Lombok

| Risorsa           | Endpoint                               | Cosa mostra                                                       |
|-------------------|----------------------------------------|-------------------------------------------------------------------|
| Product           | `/api/v1/products`                     | CRUD su PostgreSQL, eventi Kafka in ingresso e in uscita          |
| Supplier          | `/api/v1/suppliers`                    | stessa struttura, ma su MongoDB                                   |
| Category insights | `/api/v1/category-insights/{category}` | una query e un calcolo CPU bound in parallelo                     |
| Prenotazioni      | `/api/v1/ddd/...`                      | DDD + CQS: aggregati, domain service, command/query bus, domain event |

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
│   ├── simulation                  # calcolo CPU bound di Category insights
│   ├── cqs, reservation            # DDD + CQS: contratti dei bus; command, query, view, handler
├── adapter
│   ├── in/rest                     # controller, request, response, mapper, gestione degli errori
│   ├── in/messaging/kafka          # @KafkaListener: valida, mappa, chiama la port
│   ├── in/health                   # readiness verso Kafka
│   ├── out/bus/spring              # command bus e query bus sugli eventi Spring
│   ├── out/messaging/kafka         # invio degli eventi dopo il commit
│   ├── out/persistence/jpa         # Spring Data JPA: entity, repository tecnico, mapper
│   └── out/persistence/mongo       # Spring Data MongoDB: documento, repository tecnico, indici, mapper
└── config                          # Clock, executor, CORS, OpenAPI, gestione degli errori Kafka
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
| GET    | /api/v1/suppliers?name=&country=&category=&active=&page=&size=&sort=&direction= | 200 / 400 |
| GET    | /api/v1/suppliers/{id}    | 200 / 404                      |
| POST   | /api/v1/suppliers         | 201 + Location / 400 / 409     |
| PUT, PATCH | /api/v1/suppliers/{id} | 200 / 400 / 404 / 409         |
| DELETE | /api/v1/suppliers/{id}    | 204 / 404                      |
| GET    | /api/v1/category-insights/{category}?simulations= | 200 / 400 / 503 |
| GET    | /api/v1/ddd/reservations?sku=&customerCode=&page=&size=&sort=&direction= | 200 / 400 |
| GET    | /api/v1/ddd/reservations/{id} | 200 / 400 / 404            |
| POST   | /api/v1/ddd/reservations  | 201 + Location / 400 / 404 / 409 / 422 |
| PUT, PATCH | /api/v1/ddd/reservations/{id} | 200 / 400 / 404 / 409 / 422 |
| DELETE | /api/v1/ddd/reservations/{id} | 204 / 400 / 404 / 409      |
| GET    | /api/v1/ddd/stock-items?sku=&page=&size= | 200 / 400       |
| POST   | /api/v1/ddd/stock-items   | 201 / 400 / 409                |
| PATCH  | /api/v1/ddd/stock-items/{sku} | 200 / 400 / 404 / 409 / 422 |
| GET    | /actuator/health, /actuator/health/liveness, /actuator/health/readiness | 200 / 503 |
| GET    | /v3/api-docs, /swagger-ui.html | 200                       |

## Kafka

| Topic                         | Direzione | Chiave | Valore                                    |
|-------------------------------|-----------|--------|-------------------------------------------|
| `pim.product-imported.v1`     | ingresso  | SKU    | `ProductImportedMessage` (JSON)           |
| `pim.product-imported.v1.dlq` | uscita    | SKU    | messaggi scartati + header `kafka_dlt-*`  |
| `catalog.product-created.v1`  | uscita    | SKU    | `ProductCreatedMessage` (JSON)            |
| `catalog.stock-reservation.v1` | uscita   | id prenotazione | `StockReservationMessage` (JSON) |

- **Idempotenza**: uno SKU già presente viene scartato senza errore, quindi una riconsegna non crea duplicati.
- **Messaggi non validi**: vanno subito in DLQ, con i byte originali, e il consumo prosegue.
- **Invio dopo il commit**: un rollback non emette nulla.
- **Nessun outbox**: se il broker non è raggiungibile dopo il commit l'evento si perde e resta il log d'errore. In quel
  caso la richiesta HTTP attende fino a `max.block.ms` (5 secondi) e poi risponde comunque con successo.

## DDD + CQS: il bus

```
POST /api/v1/ddd/reservations ─► CommandBus ─► thread del dbExecutor
  ┌ transazione ───────────────────────────────────────────────────────────────┐
  │ PlaceReservationCommand ─► ReservationCommandHandler: salva StockReservation │
  │ ReservationPlaced ─► ReservationDomainEventHandler: impegna StockItem        │
  └ commit ────────────────────────────────────────────────────────────────────┘
  ─► Kafka catalog.stock-reservation.v1 ─► GetReservationQuery ─► risposta 201
```

- **Una transazione, un thread**: in Spring la transazione è legata al thread che l'ha aperta. Il bus sposta quindi su
  un thread del pool l'intera unità di lavoro, dal command al commit; gli handler sono normali `@EventListener`.
- **Chiamante libero**: `dispatch` restituisce un `CompletionStage`, quindi il thread HTTP non attende.
- **Tutto o niente**: se la merce non basta, l'eccezione nel secondo handler annulla anche la prenotazione e nessun
  messaggio parte.
- **Concorrenza**: il lock ottimistico (`@Version`) su `StockItem` fa fallire la seconda richiesta con 409
  `CONCURRENT_UPDATE`; il client può riprovare.
- **Bus in memoria**: nessun retry e nessuna persistenza dei messaggi.

## Differenze rispetto alla versione Quarkus

| Aspetto                | Quarkus                               | Spring Boot                                             |
|------------------------|---------------------------------------|---------------------------------------------------------|
| Controller             | `ProductResource` (JAX-RS)            | `ProductController` (Spring MVC)                        |
| Ricerca                | HQL con Panache                       | `Specification` di Spring Data JPA                      |
| Dopo il commit         | `Synchronization` JTA                 | `TransactionSynchronization`                            |
| Fornitori              | MongoDB Panache                       | Spring Data MongoDB                                     |
| Bus DDD + CQS          | eventi CDI asincroni, transazione propagata tra thread | eventi Spring, tutta l'unità di lavoro su un solo thread |
| Id di tipo errato nel path | 404                               | 400 `INVALID_ARGUMENT`                                  |
| Health                 | `/q/health/...`, elenco `checks`      | `/actuator/health/...`, mappa `components`              |
| OpenAPI                | `/q/openapi`, `/q/swagger-ui`         | `/v3/api-docs`, `/swagger-ui.html`                      |
| Errori di validazione  | `violations[].field` = `create.request.sku` | `violations[].field` = `sku`                      |
| Header della DLQ       | `dead-letter-*`                       | `kafka_dlt-*`                                           |
| Container in sviluppo  | Dev Services                          | `mvn spring-boot:test-run` (Testcontainers)             |

## Configurazione

`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `MONGO_URL`, `KAFKA_BOOTSTRAP_SERVERS`, `CORS_ORIGINS` (lista separata da virgole).
I default puntano ai container di `docker-compose.dev-runtime.yml`.

## Docker

```bash
docker build -t catalog-backend src/backend      # dalla root del repository
```

Build multi-stage: non servono JDK e Maven sull'host. Il jar è diviso in strati, quindi una modifica al codice non
ricostruisce quello delle dipendenze. Il processo gira con un utente non root; le opzioni della JVM si passano con
`JAVA_TOOL_OPTIONS`. Lo stack completo parte con `docker compose up -d --build`.

## Test

```bash
mvn test -Punit              # solo unit test, senza Docker
mvn test -Dgroups=database   # solo adapter di persistenza, su PostgreSQL e MongoDB
mvn test                     # tutto: unit + persistenza + e2e
```

- **Unit**: application service con fake in memoria; adapter con mock Mockito.
- **Persistenza**: `@DataJpaTest` su PostgreSQL e `@DataMongoTest` su MongoDB, reali; schema di Flyway.
- **E2E** (`e2e/`): applicazione completa, HTTP reale, PostgreSQL, MongoDB e Kafka in container.
