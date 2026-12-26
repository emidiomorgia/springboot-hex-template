package com.example.catalog.adapter.in.rest.reactive;

import com.example.catalog.adapter.in.rest.ResourceLocation;
import com.example.catalog.adapter.in.rest.mapper.ProductRestMapper;
import com.example.catalog.adapter.in.rest.request.CreateProductRequest;
import com.example.catalog.adapter.in.rest.request.PatchProductRequest;
import com.example.catalog.adapter.in.rest.request.ReplaceProductRequest;
import com.example.catalog.adapter.in.rest.request.SearchProductsRequest;
import com.example.catalog.adapter.in.rest.response.ErrorResponse;
import com.example.catalog.adapter.in.rest.response.PagedResponse;
import com.example.catalog.adapter.in.rest.response.ProductResponse;
import com.example.catalog.adapter.in.rest.response.ValidationErrorResponse;
import com.example.catalog.application.port.in.reactive.ReactiveProductUseCase;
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
import org.springframework.http.server.reactive.ServerHttpRequest;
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
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Adapter di ingresso REST reattivo: stesso contratto HTTP di {@code ProductController} (request, response,
 * validazione, status code, errori), ma i metodi restituiscono {@link Mono} o {@link Flux}.
 * <p>
 * WebFlux esegue questi metodi sull'event loop di Netty: non devono mai bloccare. Si sottoscrive al Mono e scrive la
 * risposta quando arriva il valore; un Mono fallito passa dallo stesso {@code RestExceptionHandler} dello stack bloccante.
 */
@RestController
@RequestMapping(path = "/api/v1/reactive/products", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Products (reactive)", description = "Catalogo prodotti con R2DBC e Reactor")
@RequiredArgsConstructor
public class ReactiveProductController {

    private final ReactiveProductUseCase productUseCase;
    private final ProductRestMapper mapper;

    // ------------------------------------------------------------------ GET /

    @GetMapping
    @Operation(summary = "Ricerca prodotti (reattiva)",
            description = "Lista paginata con filtri opzionali in querystring.")
    @ApiResponse(responseCode = "200", description = "Pagina di prodotti")
    @ApiResponse(responseCode = "400", description = "Parametri non validi",
            content = @Content(schema = @Schema(implementation = ValidationErrorResponse.class)))
    public Mono<PagedResponse<ProductResponse>> search(@Valid @ParameterObject SearchProductsRequest request) {
        return productUseCase.search(mapper.toQuery(request)).map(mapper::toPagedResponse);
    }

    // ------------------------------------------------------------ GET /stream

    @GetMapping(path = "/stream", produces = MediaType.APPLICATION_NDJSON_VALUE)
    @Operation(summary = "Flusso di prodotti (NDJSON)",
            description = "Un JSON per riga, emesso man mano che il database lo restituisce. Stessi filtri e ordinamento "
                    + "della ricerca; page e size sono ignorati.")
    @ApiResponse(responseCode = "200", description = "Flusso di prodotti")
    @ApiResponse(responseCode = "400", description = "Parametri non validi",
            content = @Content(schema = @Schema(implementation = ValidationErrorResponse.class)))
    public Flux<ProductResponse> stream(@Valid @ParameterObject SearchProductsRequest request) {
        return productUseCase.stream(mapper.toQuery(request)).map(mapper::toResponse);
    }

    // -------------------------------------------------------------- GET /{id}

    @GetMapping("/{id}")
    @Operation(summary = "Dettaglio prodotto (reattivo)")
    @ApiResponse(responseCode = "200", description = "Prodotto trovato")
    @ApiResponse(responseCode = "404", description = "Prodotto inesistente",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public Mono<ProductResponse> getById(
            @Parameter(description = "Id del prodotto", example = "1")
            @PathVariable @Positive Long id) {
        return productUseCase.getById(mapper.toQuery(id)).map(mapper::toResponse);
    }

    // ----------------------------------------------------------------- POST /

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Crea prodotto (reattivo)")
    @ApiResponse(responseCode = "201", description = "Prodotto creato; header Location valorizzato")
    @ApiResponse(responseCode = "400", description = "Request non valida",
            content = @Content(schema = @Schema(implementation = ValidationErrorResponse.class)))
    @ApiResponse(responseCode = "409", description = "SKU gia' esistente",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public Mono<ResponseEntity<ProductResponse>> create(@Valid @RequestBody CreateProductRequest request,
                                                        ServerHttpRequest httpRequest) {
        return productUseCase.create(mapper.toCommand(request))
                .map(result -> ResponseEntity.created(ResourceLocation.of(httpRequest, result.id()))
                        .body(mapper.toResponse(result)));
    }

    // ------------------------------------------------------------- PUT /{id}

    @PutMapping(path = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Sostituisce interamente un prodotto (reattivo)")
    @ApiResponse(responseCode = "200", description = "Prodotto aggiornato")
    @ApiResponse(responseCode = "400", description = "Request non valida",
            content = @Content(schema = @Schema(implementation = ValidationErrorResponse.class)))
    @ApiResponse(responseCode = "404", description = "Prodotto inesistente",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "409", description = "SKU gia' usato da un altro prodotto",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public Mono<ProductResponse> replace(@PathVariable @Positive Long id,
                                         @Valid @RequestBody ReplaceProductRequest request) {
        return productUseCase.replace(mapper.toCommand(id, request)).map(mapper::toResponse);
    }

    // ----------------------------------------------------------- PATCH /{id}

    @PatchMapping(path = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Aggiorna parzialmente un prodotto (reattivo)",
            description = "Solo i campi presenti e non null vengono modificati.")
    @ApiResponse(responseCode = "200", description = "Prodotto aggiornato")
    @ApiResponse(responseCode = "400", description = "Request non valida",
            content = @Content(schema = @Schema(implementation = ValidationErrorResponse.class)))
    @ApiResponse(responseCode = "404", description = "Prodotto inesistente",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "409", description = "SKU gia' usato da un altro prodotto",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public Mono<ProductResponse> patch(@PathVariable @Positive Long id,
                                       @Valid @RequestBody PatchProductRequest request) {
        return productUseCase.patch(mapper.toCommand(id, request)).map(mapper::toResponse);
    }

    // ---------------------------------------------------------- DELETE /{id}

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Elimina un prodotto (reattivo)")
    @ApiResponse(responseCode = "204", description = "Prodotto eliminato")
    @ApiResponse(responseCode = "404", description = "Prodotto inesistente",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public Mono<Void> delete(@PathVariable @Positive Long id) {
        return productUseCase.delete(mapper.toDeleteCommand(id));
    }
}
