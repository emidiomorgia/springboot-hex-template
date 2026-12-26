# syntax=docker/dockerfile:1
# Immagine JVM del backend, build multi-stage: non servono JDK e Maven sull'host.
#   docker build -t catalog-backend src/backend
#   docker run -p 8080:8080 -e DB_URL=... -e MONGO_URL=... -e KAFKA_BOOTSTRAP_SERVERS=... catalog-backend
# Variabili di configurazione: DB_URL, DB_USERNAME, DB_PASSWORD, MONGO_URL, KAFKA_BOOTSTRAP_SERVERS, CORS_ORIGINS.
# Opzioni della JVM: JAVA_TOOL_OPTIONS.

# --- Build ------------------------------------------------------------------
FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /build
# Prima solo il pom: lo strato delle dipendenze resta in cache finche' il pom non cambia
COPY pom.xml lombok.config ./
RUN --mount=type=cache,target=/root/.m2 mvn -B -q dependency:go-offline
COPY src ./src
RUN --mount=type=cache,target=/root/.m2 mvn -B -q package -DskipTests
# Il jar viene diviso in strati: le dipendenze cambiano meno spesso del codice
RUN java -Djarmode=tools -jar target/*.jar extract --layers --launcher --destination extracted

# --- Runtime ----------------------------------------------------------------
FROM eclipse-temurin:25-jre
WORKDIR /app

COPY --from=build /build/extracted/dependencies/ ./
COPY --from=build /build/extracted/spring-boot-loader/ ./
COPY --from=build /build/extracted/snapshot-dependencies/ ./
COPY --from=build /build/extracted/application/ ./

EXPOSE 8080
USER 1000
# La JVM si dimensiona sulla memoria del container
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "org.springframework.boot.loader.launch.JarLauncher"]
