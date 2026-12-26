package com.example.catalog;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.kafka.KafkaContainer;

/** Kafka in container: {@code @ServiceConnection} sostituisce i bootstrap server. */
@TestConfiguration(proxyBeanMethods = false)
public class KafkaTestConfiguration {

    /** Stessa versione di docker-compose.dev-runtime.yml. */
    @Bean
    @ServiceConnection
    KafkaContainer kafkaContainer() {
        return new KafkaContainer("apache/kafka:3.9.1");
    }
}
