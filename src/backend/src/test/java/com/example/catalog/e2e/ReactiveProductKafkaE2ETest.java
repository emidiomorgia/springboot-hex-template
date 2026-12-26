package com.example.catalog.e2e;

import io.restassured.http.ContentType;
import io.restassured.path.json.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.kafka.autoconfigure.KafkaConnectionDetails;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Versione reattiva di {@link ProductKafkaE2ETest}: stessi scenari ed esiti, con topic e consumer group dedicati.
 * Ogni test usa SKU univoci e filtra i record per chiave, quindi i test sono indipendenti tra loro.
 */
class ReactiveProductKafkaE2ETest extends E2ETest {

    private static final String IN_TOPIC = "pim.product-imported.reactive.v1";
    private static final String OUT_TOPIC = "catalog.product-created.reactive.v1";
    private static final String DLQ_TOPIC = "pim.product-imported.reactive.v1.dlq";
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

    private static String unique(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8);
    }

    private static String importedEvent(String sku, String name, String price) {
        return """
                {"eventId":"%s","eventType":"ProductImported","occurredAt":"2026-12-19T10:00:00Z",
                 "data":{"sku":"%s","name":"%s","description":"importato","category":"%s",
                         "price":%s,"stock":4,"active":true}}
                """.formatted(UUID.randomUUID(), sku, name, sku.toLowerCase(), price);
    }

    private void produce(String key, String value) {
        client.produce(IN_TOPIC, key, value);
    }

    /** Prodotti con categoria = sku in minuscolo (vedi importedEvent): isola i dati del test. */
    private static JsonPath productsOfCategory(String category) {
        return given().queryParam("category", category)
                .when().get("/api/v1/reactive/products")
                .then().statusCode(200)
                .extract().jsonPath();
    }

    @Test
    void imported_event_creates_product_and_emits_product_created() {
        String sku = unique("IMP");
        produce(sku, importedEvent(sku, "Mouse importato", "12.50"));

        await().atMost(TIMEOUT).untilAsserted(() ->
                assertEquals(1, productsOfCategory(sku.toLowerCase()).getInt("totalElements")));
        JsonPath product = productsOfCategory(sku.toLowerCase());
        assertEquals(sku, product.getString("items[0].sku"));
        assertEquals("Mouse importato", product.getString("items[0].name"));
        assertEquals(4, product.getInt("items[0].stock"));

        await().atMost(TIMEOUT).until(() -> client.records(OUT_TOPIC, sku).size() == 1);
        JsonPath event = JsonPath.from(client.records(OUT_TOPIC, sku).getFirst().value());
        assertEquals("ProductCreated", event.getString("eventType"));
        assertEquals(product.getLong("items[0].id"), event.getLong("data.id"));
    }

    @Test
    void same_sku_imported_twice_creates_a_single_product() {
        String sku = unique("DUP");
        produce(sku, importedEvent(sku, "Primo", "1.00"));
        produce(sku, importedEvent(sku, "Secondo", "2.00"));

        await().atMost(TIMEOUT).until(() -> client.records(OUT_TOPIC, sku).size() == 1);
        // Il secondo evento e' processato dopo il primo (stessa partizione): a quel punto e' gia' stato scartato
        await().pollDelay(Duration.ofSeconds(2)).atMost(TIMEOUT).untilAsserted(() -> {
            JsonPath products = productsOfCategory(sku.toLowerCase());
            assertEquals(1, products.getInt("totalElements"));
            assertEquals("Primo", products.getString("items[0].name"));
        });
        assertEquals(1, client.records(OUT_TOPIC, sku).size());
    }

    @Test
    void rest_creation_emits_product_created_keyed_by_sku() {
        String sku = unique("REST");
        long id = given().contentType(ContentType.JSON)
                .body(Map.of("sku", sku, "name", "Tastiera", "category", "rest-kafka",
                        "price", 49.90, "stock", 2, "active", true))
                .when().post("/api/v1/reactive/products")
                .then().statusCode(201)
                .extract().jsonPath().getLong("id");

        await().atMost(TIMEOUT).until(() -> client.records(OUT_TOPIC, sku).size() == 1);
        JsonPath event = JsonPath.from(client.records(OUT_TOPIC, sku).getFirst().value());
        assertEquals("ProductCreated", event.getString("eventType"));
        assertEquals(id, event.getLong("data.id"));
        assertEquals(sku, event.getString("data.sku"));
        assertEquals("Tastiera", event.getString("data.name"));
    }

    @Test
    void duplicate_rest_creation_does_not_emit_a_second_event() {
        String sku = unique("REST409");
        var body = Map.of("sku", sku, "name", "Monitor", "category", "rest-kafka",
                "price", 199.0, "stock", 1, "active", true);

        given().contentType(ContentType.JSON).body(body).when().post("/api/v1/reactive/products").then().statusCode(201);
        given().contentType(ContentType.JSON).body(body).when().post("/api/v1/reactive/products").then().statusCode(409);

        await().atMost(TIMEOUT).until(() -> client.records(OUT_TOPIC, sku).size() == 1);
        await().pollDelay(Duration.ofSeconds(2)).atMost(TIMEOUT)
                .until(() -> client.records(OUT_TOPIC, sku).size() == 1);
    }

    @Test
    void invalid_event_goes_to_dead_letter_queue() {
        String sku = unique("BAD");
        produce(sku, importedEvent(sku, "Prezzo negativo", "-5"));

        await().atMost(TIMEOUT).until(() -> client.records(DLQ_TOPIC, sku).size() == 1);
        given().queryParam("category", sku.toLowerCase())
                .when().get("/api/v1/reactive/products")
                .then().statusCode(200).body("totalElements", equalTo(0));
    }

    @Test
    void malformed_json_goes_to_dead_letter_queue_without_stopping_the_consumer() {
        String bad = unique("MALFORMED");
        String good = unique("AFTER");
        produce(bad, "{ non e' json");
        produce(good, importedEvent(good, "Dopo il messaggio rotto", "3.00"));

        await().atMost(TIMEOUT).until(() -> client.records(DLQ_TOPIC, bad).size() == 1);
        assertEquals("{ non e' json", client.records(DLQ_TOPIC, bad).getFirst().value());
        await().atMost(TIMEOUT).untilAsserted(() ->
                assertEquals(1, productsOfCategory(good.toLowerCase()).getInt("totalElements")));
    }
}
