package com.example.catalog;

import org.springframework.boot.SpringApplication;

/** Sviluppo locale senza compose: {@code mvn spring-boot:test-run} avvia l'applicazione con i container di test. */
public class TestCatalogApplication {

    public static void main(String[] args) {
        SpringApplication.from(CatalogApplication::main)
                .with(PostgresTestConfiguration.class, MongoTestConfiguration.class, KafkaTestConfiguration.class)
                .run(args);
    }
}
