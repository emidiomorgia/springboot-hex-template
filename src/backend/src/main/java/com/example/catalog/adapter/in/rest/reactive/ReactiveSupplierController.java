package com.example.catalog.adapter.in.rest.reactive;

import com.example.catalog.adapter.in.rest.ResourceLocation;
import com.example.catalog.adapter.in.rest.mapper.SupplierRestMapper;
import com.example.catalog.adapter.in.rest.request.CreateSupplierRequest;
import com.example.catalog.adapter.in.rest.request.PatchSupplierRequest;
import com.example.catalog.adapter.in.rest.request.ReplaceSupplierRequest;
import com.example.catalog.adapter.in.rest.request.SearchSuppliersRequest;
import com.example.catalog.adapter.in.rest.response.ErrorResponse;
import com.example.catalog.adapter.in.rest.response.PagedResponse;
import com.example.catalog.adapter.in.rest.response.SupplierResponse;
import com.example.catalog.adapter.in.rest.response.ValidationErrorResponse;
import com.example.catalog.application.port.in.reactive.ReactiveSupplierUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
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
 * Adapter di ingresso REST reattivo: stesso contratto HTTP di {@code SupplierController} (request, response,
 * validazione, status code, errori), ma i metodi restituiscono {@link Mono} o {@link Flux}.
 * <p>
 * WebFlux esegue questi metodi sull'event loop di Netty: non devono mai bloccare. Si sottoscrive al Mono e scrive la
 * risposta quando arriva il valore; un Mono fallito passa dallo stesso {@code RestExceptionHandler} dello stack bloccante.
 */
@RestController
@RequestMapping(path = "/api/v1/reactive/suppliers", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Suppliers (reactive)", description = "Fornitori con MongoDB reattivo e Reactor")
@RequiredArgsConstructor
public class ReactiveSupplierController {

    private final ReactiveSupplierUseCase supplierUseCase;
    private final SupplierRestMapper mapper;

    // ------------------------------------------------------------------ GET /

    @GetMapping
    @Operation(summary = "Ricerca fornitori (reattiva)",
            description = "Lista paginata con filtri opzionali in querystring.")
    @ApiResponse(responseCode = "200", description = "Pagina di fornitori")
    @ApiResponse(responseCode = "400", description = "Parametri non validi",
            content = @Content(schema = @Schema(implementation = ValidationErrorResponse.class)))
    public Mono<PagedResponse<SupplierResponse>> search(@Valid @ParameterObject SearchSuppliersRequest request) {
        return supplierUseCase.search(mapper.toQuery(request)).map(mapper::toPagedResponse);
    }

    // ------------------------------------------------------------ GET /stream

    @GetMapping(path = "/stream", produces = MediaType.APPLICATION_NDJSON_VALUE)
    @Operation(summary = "Flusso di fornitori (NDJSON)",
            description = "Un JSON per riga, emesso man mano che il database lo restituisce. Stessi filtri e ordinamento "
                    + "della ricerca; page e size sono ignorati.")
    @ApiResponse(responseCode = "200", description = "Flusso di fornitori")
    @ApiResponse(responseCode = "400", description = "Parametri non validi",
            content = @Content(schema = @Schema(implementation = ValidationErrorResponse.class)))
    public Flux<SupplierResponse> stream(@Valid @ParameterObject SearchSuppliersRequest request) {
        return supplierUseCase.stream(mapper.toQuery(request)).map(mapper::toResponse);
    }

    // -------------------------------------------------------------- GET /{id}

    @GetMapping("/{id}")
    @Operation(summary = "Dettaglio fornitore (reattivo)")
    @ApiResponse(responseCode = "200", description = "Fornitore trovato")
    @ApiResponse(responseCode = "404", description = "Fornitore inesistente",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public Mono<SupplierResponse> getById(
            @Parameter(description = "Id del fornitore", example = "6763f0c2a1b2c3d4e5f60718")
            @PathVariable String id) {
        return supplierUseCase.getById(mapper.toQuery(id)).map(mapper::toResponse);
    }

    // ----------------------------------------------------------------- POST /

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Crea fornitore (reattivo)")
    @ApiResponse(responseCode = "201", description = "Fornitore creato; header Location valorizzato")
    @ApiResponse(responseCode = "400", description = "Request non valida",
            content = @Content(schema = @Schema(implementation = ValidationErrorResponse.class)))
    @ApiResponse(responseCode = "409", description = "Codice fornitore gia' esistente",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public Mono<ResponseEntity<SupplierResponse>> create(@Valid @RequestBody CreateSupplierRequest request,
                                                         ServerHttpRequest httpRequest) {
        return supplierUseCase.create(mapper.toCommand(request))
                .map(result -> ResponseEntity.created(ResourceLocation.of(httpRequest, result.id()))
                        .body(mapper.toResponse(result)));
    }

    // ------------------------------------------------------------- PUT /{id}

    @PutMapping(path = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Sostituisce interamente un fornitore (reattivo)")
    @ApiResponse(responseCode = "200", description = "Fornitore aggiornato")
    @ApiResponse(responseCode = "400", description = "Request non valida",
            content = @Content(schema = @Schema(implementation = ValidationErrorResponse.class)))
    @ApiResponse(responseCode = "404", description = "Fornitore inesistente",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "409", description = "Codice gia' usato da un altro fornitore",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public Mono<SupplierResponse> replace(@PathVariable String id,
                                          @Valid @RequestBody ReplaceSupplierRequest request) {
        return supplierUseCase.replace(mapper.toCommand(id, request)).map(mapper::toResponse);
    }

    // ----------------------------------------------------------- PATCH /{id}

    @PatchMapping(path = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Aggiorna parzialmente un fornitore (reattivo)",
            description = "Solo i campi presenti e non null vengono modificati; categories sostituisce l'elenco.")
    @ApiResponse(responseCode = "200", description = "Fornitore aggiornato")
    @ApiResponse(responseCode = "400", description = "Request non valida",
            content = @Content(schema = @Schema(implementation = ValidationErrorResponse.class)))
    @ApiResponse(responseCode = "404", description = "Fornitore inesistente",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "409", description = "Codice gia' usato da un altro fornitore",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public Mono<SupplierResponse> patch(@PathVariable String id,
                                        @Valid @RequestBody PatchSupplierRequest request) {
        return supplierUseCase.patch(mapper.toCommand(id, request)).map(mapper::toResponse);
    }

    // ---------------------------------------------------------- DELETE /{id}

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Elimina un fornitore (reattivo)")
    @ApiResponse(responseCode = "204", description = "Fornitore eliminato")
    @ApiResponse(responseCode = "404", description = "Fornitore inesistente",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public Mono<Void> delete(@PathVariable String id) {
        return supplierUseCase.delete(mapper.toDeleteCommand(id));
    }
}
