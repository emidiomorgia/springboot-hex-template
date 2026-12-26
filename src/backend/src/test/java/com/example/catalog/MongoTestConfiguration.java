package com.example.catalog;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.mongodb.MongoDBContainer;

/** MongoDB in container: {@code @ServiceConnection} sostituisce l'URI. */
@TestConfiguration(proxyBeanMethods = false)
public class MongoTestConfiguration {

    /** Stessa versione di docker-compose.dev-runtime.yml. */
    @Bean
    @ServiceConnection
    MongoDBContainer mongoContainer() {
        return new MongoDBContainer("mongo:8.0");
    }
}
