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
        description = "Hexagonal Architecture con Spring Boot. Prodotti su PostgreSQL.",
        contact = @Contact(name = "Team Catalog", email = "team@example.com")))
public class OpenApiConfig {
}
