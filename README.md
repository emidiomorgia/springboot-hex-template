# springboot-hex-template

Template di architettura esagonale con Spring Boot, PostgreSQL, MongoDB e Kafka: monorepo con backend e frontend
dell'applicazione catalogo. È il porting di
[quarkus-hex-template](https://github.com/emidiomorgia/quarkus-hex-template): stessi package, stesse API e stessi topic.

Il branch `main` è bloccante, su Spring MVC. La versione reattiva (WebFlux, Spring Data R2DBC) vive nel branch
[`reactive`](https://github.com/emidiomorgia/springboot-hex-template/tree/reactive).

```
.
├── docker-compose.dev-runtime.yml   # solo dipendenze: PostgreSQL, MongoDB, Kafka, Redpanda Console
├── docker-compose.yml               # stack completo: dipendenze + immagini di backend e frontend
├── src
│   ├── backend      # Spring Boot 4.2 · Java 25 · Maven · architettura esagonale (vedi src/backend/README.md)
│   │   ├── pom.xml
│   │   ├── Dockerfile           # immagine JVM del backend (build multi-stage)
│   │   └── src/main, src/test
│   └── frontend     # React · TypeScript · Vite · shadcn/ui (vedi src/frontend/README.md)
│       └── Dockerfile           # build Node + nginx, configurazione runtime da variabili d'ambiente
└── README.md
```

## Come avviare

Tre modi, dal più leggero al più completo. In tutti, le dipendenze di runtime (PostgreSQL, MongoDB, Kafka e
Redpanda Console) vengono da un'unica definizione: `docker-compose.dev-runtime.yml`.

| Scenario                                     | Container                           | Processi locali                  |
|----------------------------------------------|-------------------------------------|----------------------------------|
| [1. Sviluppo del backend](#1-sviluppo-del-backend)                   | runtime                             | backend (`mvn spring-boot:run`)  |
| [2. Sviluppo del frontend](#2-sviluppo-del-frontend)                 | runtime                             | backend + frontend (`npm run dev`) |
| [3. Tutto nei container](#3-tutto-nei-container)                     | runtime + backend + frontend        | nessuno                          |

Prerequisiti: Docker con Compose v2, Java 25 e Maven (scenari 1 e 2), Node.js 20.19+ o 22.12+ (scenario 2).

### 1. Sviluppo del backend

Dalla root del repository:

```bash
# dipendenze di runtime: --wait attende che i container siano healthy
docker compose -f docker-compose.dev-runtime.yml up -d --wait

# backend: i default della configurazione puntano ai container del compose
cd src/backend
mvn spring-boot:run
```

| Servizio          | URL / porta                                            |
|-------------------|--------------------------------------------------------|
| Backend           | http://localhost:8080 (Swagger UI: `/swagger-ui.html`) |
| Redpanda Console  | http://localhost:8081                                  |
| PostgreSQL        | localhost:5432 (catalog/catalog)                       |
| MongoDB           | localhost:27017                                        |
| Kafka             | localhost:9092                                         |

Senza il compose basta `mvn spring-boot:test-run`: avvia container propri (Testcontainers), con porte casuali, che si
fermano insieme all'applicazione. I dati restano invece nei container del compose finché non li rimuovi.

```bash
mvn test                                                          # unit + persistenza + e2e (usano sempre container propri)
docker compose -f docker-compose.dev-runtime.yml down              # dalla root: ferma e rimuove le dipendenze (e i dati)
```

### 2. Sviluppo del frontend

Tre terminali, dalla root del repository:

```bash
# terminale 1: dipendenze di runtime
docker compose -f docker-compose.dev-runtime.yml up -d --wait

# terminale 2: backend su http://localhost:8080
cd src/backend
mvn spring-boot:run

# terminale 3: frontend in dev mode (hot reload) su http://localhost:5173
cd src/frontend
npm install                     # solo la prima volta o quando cambia package-lock.json
npm run dev
```

Apri http://localhost:5173. Il frontend chiama il backend su `http://localhost:8080`, che consente questa origine via
CORS (`CORS_ORIGINS`). Per usare un altro backend copia `src/frontend/.env.example` in
`src/frontend/.env.local` e cambia `VITE_API_BASE_URL`; se cambia l'origine del frontend, aggiorna `CORS_ORIGINS` sul
backend.

```bash
cd src/frontend
npm test                        # Vitest
npm run lint                    # oxlint
npm run build                   # type-check + build in dist/
```

Lo scenario 1 senza il compose funziona anche qui: con `mvn spring-boot:test-run` il frontend vede lo stesso backend su 8080.

### 3. Tutto nei container

Dalla root del repository:

```bash
docker compose up -d --build    # costruisce le immagini di frontend e backend e avvia tutto
docker compose logs -f backend  # log di un servizio
docker compose down             # ferma e rimuove i container (e i dati)
```

| Servizio          | URL / porta                                            |
|-------------------|--------------------------------------------------------|
| Frontend          | http://localhost:3000                                  |
| Backend           | http://localhost:8080 (Swagger UI: `/swagger-ui.html`) |
| Redpanda Console  | http://localhost:8081                                  |
| PostgreSQL        | localhost:5432 (catalog/catalog)                       |
| MongoDB           | localhost:27017                                        |
| Kafka             | localhost:9092 (dai container: `kafka:29092`)          |

`docker-compose.yml` include `docker-compose.dev-runtime.yml` e aggiunge i servizi `backend` e
`frontend`. I due file usano lo stesso nome di progetto (`catalog`), quindi condividono gli stessi container delle
dipendenze: se le hai già avviate per lo scenario 1 o 2, vengono riusate.

Prima di passare dallo scenario 3 a uno dei primi due ferma i container di backend e frontend, perché occupano le
porte 8080 e 3000:

```bash
docker compose stop backend frontend
```

## Documentazione

- Backend (architettura, API, Kafka, DDD + CQS, differenze da Quarkus): [src/backend/README.md](src/backend/README.md)
- Frontend (pagine, configurazione, immagine Docker, struttura): [src/frontend/README.md](src/frontend/README.md)
