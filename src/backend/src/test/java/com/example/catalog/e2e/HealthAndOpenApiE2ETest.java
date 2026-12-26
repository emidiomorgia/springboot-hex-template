package com.example.catalog.e2e;

import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.hasKey;

class HealthAndOpenApiE2ETest extends E2ETest {

    @Test
    void liveness_is_up() {
        given().when().get("/actuator/health/liveness")
                .then()
                .statusCode(200)
                .body("status", equalTo("UP"));
    }

    @Test
    void readiness_includes_databases_and_kafka() {
        given().when().get("/actuator/health/readiness")
                .then()
                .statusCode(200)
                .body("status", equalTo("UP"))
                .body("components.db.status", equalTo("UP"))
                .body("components.r2dbc.status", equalTo("UP"))
                .body("components.mongo.status", equalTo("UP"))
                .body("components.kafka.status", equalTo("UP"));
    }

    @Test
    void health_is_readable_from_the_frontend_origin() {
        given().header("Origin", "http://localhost:5173")
                .when().get("/actuator/health")
                .then()
                .statusCode(200)
                .header("Access-Control-Allow-Origin", equalTo("http://localhost:5173"));
    }

    @Test
    void openapi_document_describes_the_api() {
        given().when().get("/v3/api-docs")
                .then()
                .statusCode(200)
                .body("info.title", equalTo("Catalog API"))
                .body("paths", hasKey("/api/v1/products"))
                .body("paths", hasKey("/api/v1/products/{id}"))
                .body("paths", hasKey("/api/v1/suppliers"))
                .body("paths", hasKey("/api/v1/suppliers/{id}"))
                .body("paths", hasKey("/api/v1/category-insights/{category}"))
                .body("paths", hasKey("/api/v1/reactive/products"))
                .body("paths", hasKey("/api/v1/reactive/products/stream"))
                .body("paths", hasKey("/api/v1/reactive/suppliers/{id}"))
                .body("paths", hasKey("/api/v1/reactive/category-insights/{category}"))
                .body("paths", hasKey("/api/v1/ddd/reservations"))
                .body("paths", hasKey("/api/v1/ddd/reservations/{id}"))
                .body("paths", hasKey("/api/v1/ddd/stock-items"))
                .body("paths", hasKey("/api/v1/ddd/stock-items/{sku}"))
                .body("paths.'/api/v1/products'.get.parameters.name",
                        hasItems("name", "category", "minPrice", "maxPrice", "active", "page", "size", "sort", "direction"));
    }

    @Test
    void swagger_ui_is_available() {
        given().when().get("/swagger-ui.html")
                .then().statusCode(200);
    }
}
