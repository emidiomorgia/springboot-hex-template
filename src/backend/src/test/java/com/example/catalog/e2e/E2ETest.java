package com.example.catalog.e2e;

import com.example.catalog.KafkaTestConfiguration;
import com.example.catalog.MongoTestConfiguration;
import com.example.catalog.PostgresTestConfiguration;
import io.restassured.RestAssured;
import io.restassured.common.config.NumberReturnType;
import io.restassured.config.JsonConfig;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;

/**
 * Base dei test end-to-end: applicazione completa su una porta casuale, con PostgreSQL, MongoDB e Kafka in container.
 * La configurazione e' identica per tutte le sottoclassi, quindi Spring riusa lo stesso contesto e gli stessi container.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({PostgresTestConfiguration.class, MongoTestConfiguration.class, KafkaTestConfiguration.class})
abstract class E2ETest {

    @LocalServerPort
    private int port;

    @BeforeEach
    void configureRestAssured() {
        RestAssured.port = port;
        RestAssured.config = RestAssured.config()
                .jsonConfig(JsonConfig.jsonConfig().numberReturnType(NumberReturnType.DOUBLE));
    }
}
