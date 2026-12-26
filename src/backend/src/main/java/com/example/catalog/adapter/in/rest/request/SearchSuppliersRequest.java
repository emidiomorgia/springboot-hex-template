package com.example.catalog.adapter.in.rest.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.Setter;
import io.swagger.v3.oas.annotations.Parameter;

/**
 * Parametri in querystring per GET /api/v1/suppliers, raccolti da Spring MVC tramite i setter.
 * I valori iniziali dei campi sono i default dei parametri assenti.
 * Esempio: ?name=peri&country=IT&category=audio&active=true&page=0&size=20&sort=name&direction=asc
 */
@Getter
@Setter
public class SearchSuppliersRequest {

    @Parameter(description = "Contenuto nel nome (case-insensitive)", example = "peri")
    private String name;

    @Pattern(regexp = "^[A-Za-z]{2}$")
    @Parameter(description = "Paese, codice ISO a 2 lettere", example = "IT")
    private String country;

    @Parameter(description = "Categoria fornita (match esatto, case-insensitive)", example = "audio")
    private String category;

    @Parameter(description = "Filtra per stato attivo", example = "true")
    private Boolean active;

    @Min(0)
    @Parameter(description = "Indice pagina, 0-based", example = "0")
    private int page = 0;

    @Min(1) @Max(100)
    @Parameter(description = "Elementi per pagina (1-100)", example = "20")
    private int size = 20;

    @Pattern(regexp = "name|code|createdAt")
    @Parameter(description = "Campo di ordinamento: name, code, createdAt", example = "name")
    private String sort = "name";

    @Pattern(regexp = "(?i)asc|desc")
    @Parameter(description = "Direzione: asc | desc", example = "asc")
    private String direction = "asc";
}
