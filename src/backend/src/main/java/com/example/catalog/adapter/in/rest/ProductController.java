package com.example.catalog.adapter.in.rest;

import com.example.catalog.adapter.in.rest.mapper.ProductRestMapper;
import com.example.catalog.adapter.in.rest.request.CreateProductRequest;
import com.example.catalog.adapter.in.rest.request.PatchProductRequest;
import com.example.catalog.adapter.in.rest.request.ReplaceProductRequest;
import com.example.catalog.adapter.in.rest.request.SearchProductsRequest;
import com.example.catalog.adapter.in.rest.response.ErrorResponse;
import com.example.catalog.adapter.in.rest.response.PagedResponse;
import com.example.catalog.adapter.in.rest.response.ProductResponse;
import com.example.catalog.adapter.in.rest.response.ValidationErrorResponse;
import com.example.catalog.application.dto.ProductResult;
import com.example.catalog.application.port.in.ProductUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

/**
 * Adapter di ingresso REST (driving adapter).
 * <p>
 * Responsabilita': validazione del contratto HTTP, mappatura request -> command/query,
 * invocazione della port di ingresso, mappatura result -> response, status code.
 * Non contiene logica applicativa e non conosce il repository.
 */
@RestController
@RequestMapping(path = "/api/v1/products", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Products", description = "Gestione del catalogo prodotti")
@RequiredArgsConstructor
public class ProductController {

    private final ProductUseCase productUseCase;
    private final ProductRestMapper mapper;

    // ------------------------------------------------------------------ GET /

    @GetMapping
    @Operation(summary = "Ricerca prodotti",
            description = "Lista paginata con filtri opzionali in querystring.")
    @ApiResponse(responseCode = "200", description = "Pagina di prodotti")
    @ApiResponse(responseCode = "400", description = "Parametri non validi",
            content = @Content(schema = @Schema(implementation = ValidationErrorResponse.class)))
    public PagedResponse<ProductResponse> search(@Valid @ParameterObject SearchProductsRequest request) {
        var query = mapper.toQuery(request);
        var page = productUseCase.search(query);
        return mapper.toPagedResponse(page);
    }

    // -------------------------------------------------------------- GET /{id}

    @GetMapping("/{id}")
    @Operation(summary = "Dettaglio prodotto")
    @ApiResponse(responseCode = "200", description = "Prodotto trovato")
    @ApiResponse(responseCode = "404", description = "Prodotto inesistente",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public ProductResponse getById(
            @Parameter(description = "Id del prodotto", example = "1")
            @PathVariable @Positive Long id) {
        ProductResult result = productUseCase.getById(mapper.toQuery(id));
        return mapper.toResponse(result);
    }

    // ----------------------------------------------------------------- POST /

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Crea prodotto")
    @ApiResponse(responseCode = "201", description = "Prodotto creato; header Location valorizzato")
    @ApiResponse(responseCode = "400", description = "Request non valida",
            content = @Content(schema = @Schema(implementation = ValidationErrorResponse.class)))
    @ApiResponse(responseCode = "409", description = "SKU gia' esistente",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public ResponseEntity<ProductResponse> create(@Valid @RequestBody CreateProductRequest request) {
        ProductResult result = productUseCase.create(mapper.toCommand(request));

        URI location = ServletUriComponentsBuilder.fromCurrentRequestUri()
                .path("/{id}")
                .build(result.id());
        return ResponseEntity.created(location).body(mapper.toResponse(result));
    }

    // ------------------------------------------------------------- PUT /{id}

    @PutMapping(path = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Sostituisce interamente un prodotto")
    @ApiResponse(responseCode = "200", description = "Prodotto aggiornato")
    @ApiResponse(responseCode = "400", description = "Request non valida",
            content = @Content(schema = @Schema(implementation = ValidationErrorResponse.class)))
    @ApiResponse(responseCode = "404", description = "Prodotto inesistente",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "409", description = "SKU gia' usato da un altro prodotto",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public ProductResponse replace(@PathVariable @Positive Long id,
                                   @Valid @RequestBody ReplaceProductRequest request) {
        ProductResult result = productUseCase.replace(mapper.toCommand(id, request));
        return mapper.toResponse(result);
    }

    // ----------------------------------------------------------- PATCH /{id}

    @PatchMapping(path = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Aggiorna parzialmente un prodotto",
            description = "Solo i campi presenti e non null vengono modificati.")
    @ApiResponse(responseCode = "200", description = "Prodotto aggiornato")
    @ApiResponse(responseCode = "400", description = "Request non valida",
            content = @Content(schema = @Schema(implementation = ValidationErrorResponse.class)))
    @ApiResponse(responseCode = "404", description = "Prodotto inesistente",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "409", description = "SKU gia' usato da un altro prodotto",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public ProductResponse patch(@PathVariable @Positive Long id,
                                 @Valid @RequestBody PatchProductRequest request) {
        ProductResult result = productUseCase.patch(mapper.toCommand(id, request));
        return mapper.toResponse(result);
    }

    // ---------------------------------------------------------- DELETE /{id}

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Elimina un prodotto")
    @ApiResponse(responseCode = "204", description = "Prodotto eliminato")
    @ApiResponse(responseCode = "404", description = "Prodotto inesistente",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public void delete(@PathVariable @Positive Long id) {
        productUseCase.delete(mapper.toDeleteCommand(id));
    }
}
