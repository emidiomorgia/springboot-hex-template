package com.example.catalog.adapter.in.rest.request;

import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * Parametri in querystring per GET /api/v1/products, raccolti da Spring MVC tramite i setter.
 * I valori iniziali dei campi sono i default dei parametri assenti.
 * Esempio: ?name=tast&category=peripherals&minPrice=10&maxPrice=100&active=true&page=0&size=20&sort=price&direction=desc
 */
@Getter
@Setter
public class SearchProductsRequest {

    @Parameter(description = "Contenuto nel nome (case-insensitive)", example = "tast")
    private String name;

    @Parameter(description = "Categoria (match esatto, case-insensitive)", example = "peripherals")
    private String category;

    @DecimalMin("0.00")
    @Parameter(description = "Prezzo minimo incluso", example = "10.00")
    private BigDecimal minPrice;

    @DecimalMin("0.00")
    @Parameter(description = "Prezzo massimo incluso", example = "100.00")
    private BigDecimal maxPrice;

    @Parameter(description = "Filtra per stato attivo", example = "true")
    private Boolean active;

    @Min(0)
    @Parameter(description = "Indice pagina, 0-based", example = "0")
    private int page = 0;

    @Min(1) @Max(100)
    @Parameter(description = "Elementi per pagina (1-100)", example = "20")
    private int size = 20;

    @Pattern(regexp = "name|price|sku|createdAt")
    @Parameter(description = "Campo di ordinamento: name, price, sku, createdAt", example = "price")
    private String sort = "name";

    @Pattern(regexp = "(?i)asc|desc")
    @Parameter(description = "Direzione: asc | desc", example = "desc")
    private String direction = "asc";
}
