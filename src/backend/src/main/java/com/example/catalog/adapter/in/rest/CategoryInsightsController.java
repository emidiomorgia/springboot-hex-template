package com.example.catalog.adapter.in.rest;

import com.example.catalog.adapter.in.rest.mapper.CategoryInsightsRestMapper;
import com.example.catalog.adapter.in.rest.response.CategoryInsightsResponse;
import com.example.catalog.adapter.in.rest.response.ErrorResponse;
import com.example.catalog.adapter.in.rest.response.ValidationErrorResponse;
import com.example.catalog.application.port.in.CategoryInsightsUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Adapter di ingresso REST del terzo use case. Stesse responsabilita' di {@link ProductController}:
 * validazione, request -> query, port di ingresso, result -> response.
 * <p>
 * Endpoint bloccante: il thread della richiesta attende i due task paralleli.
 * La concorrenza e' un dettaglio dell'application service, non del contratto HTTP.
 */
@RestController
@RequestMapping(path = "/api/v1/category-insights", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Category insights", description = "Statistiche e simulazione della domanda per categoria")
@RequiredArgsConstructor
public class CategoryInsightsController {

    private final CategoryInsightsUseCase categoryInsightsUseCase;
    private final CategoryInsightsRestMapper mapper;

    @GetMapping("/{category}")
    @Operation(summary = "Insight di una categoria",
            description = "Legge le statistiche dei prodotti dal database e, in parallelo, esegue una simulazione "
                    + "Monte Carlo della domanda (CPU bound). Risponde quando entrambe sono terminate.")
    @ApiResponse(responseCode = "200", description = "Insight calcolati")
    @ApiResponse(responseCode = "400", description = "Parametri non validi",
            content = @Content(schema = @Schema(implementation = ValidationErrorResponse.class)))
    @ApiResponse(responseCode = "503", description = "Calcolo non terminato entro il timeout",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public CategoryInsightsResponse getInsights(
            @Parameter(description = "Categoria (case-insensitive)", example = "peripherals")
            @PathVariable @NotBlank @Size(max = 100) String category,
            @Parameter(description = "Iterazioni della simulazione Monte Carlo (carico CPU)", example = "1000000")
            @RequestParam(defaultValue = "1000000") @Min(1_000) @Max(10_000_000) int simulations) {
        var result = categoryInsightsUseCase.getInsights(mapper.toQuery(category, simulations));
        return mapper.toResponse(result);
    }
}
