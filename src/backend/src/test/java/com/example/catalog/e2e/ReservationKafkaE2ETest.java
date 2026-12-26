package com.example.catalog.e2e;

import io.restassured.http.ContentType;
import io.restassured.path.json.JsonPath;
import io.restassured.response.Response;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.kafka.autoconfigure.KafkaConnectionDetails;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** Integration event delle prenotazioni su Kafka reale: uno per operazione confermata. */
class ReservationKafkaE2ETest extends E2ETest {

    private static final String TOPIC = "catalog.stock-reservation.v1";
    private static final Duration TIMEOUT = Duration.ofSeconds(20);

    @Autowired
    KafkaConnectionDetails kafka;

    private KafkaTestClient client;

    @BeforeEach
    void openClient() {
        client = new KafkaTestClient(kafka.getBootstrapServers());
    }

    @AfterEach
    void closeClient() {
        client.close();
    }

    private List<JsonPath> eventsOf(String sku) {
        return client.records(TOPIC).stream().map(r -> JsonPath.from(r.value()))
                .filter(json -> sku.equals(json.getString("data.sku"))).toList();
    }

    private static Response place(String sku, String customer, int quantity) {
        return given().contentType(ContentType.JSON)
                .body(Map.of("sku", sku, "customerCode", customer, "quantity", quantity))
                .when().post("/api/v1/ddd/reservations");
    }

    @Test
    void emits_one_event_per_committed_operation_and_none_on_rollback() {
        String sku = "KAFKA-" + UUID.randomUUID().toString().substring(0, 8);
        given().contentType(ContentType.JSON).body(Map.of("sku", sku, "productName", "Mouse", "onHand", 100))
                .when().post("/api/v1/ddd/stock-items").then().statusCode(201);

        String id = place(sku, "A", 50).then().statusCode(201).extract().jsonPath().getString("id");
        place(sku, "B", 50).then().statusCode(201);
        place(sku, "C", 10).then().statusCode(422); // rollback nel secondo handler
        given().when().delete("/api/v1/ddd/reservations/{id}", id).then().statusCode(204);

        await().atMost(TIMEOUT).until(() -> eventsOf(sku).size() >= 3);
        await().pollDelay(Duration.ofSeconds(2)).atMost(TIMEOUT).until(() -> eventsOf(sku).size() == 3);

        var ofFirst = client.records(TOPIC, id).stream().map(r -> JsonPath.from(r.value())).toList();
        assertEquals(List.of("StockReservationConfirmed", "StockReservationCancelled"),
                ofFirst.stream().map(json -> json.getString("eventType")).toList());
        assertEquals(50, ofFirst.getFirst().getInt("data.available"));
        assertEquals(50, ofFirst.getLast().getInt("data.available"));
    }
}
