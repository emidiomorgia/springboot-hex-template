package com.example.catalog.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Contact;
import io.swagger.v3.oas.annotations.info.Info;
import org.springframework.context.annotation.Configuration;

/** Metadati globali OpenAPI. Documento su /v3/api-docs, UI su /swagger-ui.html. */
@Configuration(proxyBeanMethods = false)
@OpenAPIDefinition(info = @Info(
        title = "Catalog API",
        version = "1.0.0",
        description = "Hexagonal Architecture: esempi di livello 1 (senza DDD e CQS) e una sezione DDD + CQS. "
                + "Prodotti su PostgreSQL, fornitori su MongoDB, insight di categoria calcolati in parallelo; "
                + "prenotazioni e giacenze mostrano DDD + CQS (/api/v1/ddd/...). "
                + "Prodotti, fornitori e insight hanno anche una versione reattiva (/api/v1/reactive/...).",
        contact = @Contact(name = "Team Catalog", email = "team@example.com")))
public class OpenApiConfig {
}
