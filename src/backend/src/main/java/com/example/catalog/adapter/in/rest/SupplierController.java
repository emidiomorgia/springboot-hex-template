package com.example.catalog.adapter.in.rest;

import com.example.catalog.adapter.in.rest.mapper.SupplierRestMapper;
import com.example.catalog.adapter.in.rest.request.CreateSupplierRequest;
import com.example.catalog.adapter.in.rest.request.PatchSupplierRequest;
import com.example.catalog.adapter.in.rest.request.ReplaceSupplierRequest;
import com.example.catalog.adapter.in.rest.request.SearchSuppliersRequest;
import com.example.catalog.adapter.in.rest.response.ErrorResponse;
import com.example.catalog.adapter.in.rest.response.PagedResponse;
import com.example.catalog.adapter.in.rest.response.SupplierResponse;
import com.example.catalog.adapter.in.rest.response.ValidationErrorResponse;
import com.example.catalog.application.dto.SupplierResult;
import com.example.catalog.application.port.in.SupplierUseCase;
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
 * Adapter di ingresso REST per i fornitori: stessa struttura di {@link ProductController}.
 * Non sa che dietro la port c'e' MongoDB; l'id e' una stringa opaca
 * (un id inesistente o malformato produce 404).
 */
@RestController
@RequestMapping(path = "/api/v1/suppliers", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Suppliers", description = "Gestione dei fornitori")
@RequiredArgsConstructor
public class SupplierController {

    private final SupplierUseCase supplierUseCase;
    private final SupplierRestMapper mapper;

    // ------------------------------------------------------------------ GET /

    @GetMapping
    @Operation(summary = "Ricerca fornitori",
            description = "Lista paginata con filtri opzionali in querystring.")
    @ApiResponse(responseCode = "200", description = "Pagina di fornitori")
    @ApiResponse(responseCode = "400", description = "Parametri non validi",
            content = @Content(schema = @Schema(implementation = ValidationErrorResponse.class)))
    public PagedResponse<SupplierResponse> search(@Valid @ParameterObject SearchSuppliersRequest request) {
        var query = mapper.toQuery(request);
        var page = supplierUseCase.search(query);
        return mapper.toPagedResponse(page);
    }

    // -------------------------------------------------------------- GET /{id}

    @GetMapping("/{id}")
    @Operation(summary = "Dettaglio fornitore")
    @ApiResponse(responseCode = "200", description = "Fornitore trovato")
    @ApiResponse(responseCode = "404", description = "Fornitore inesistente",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public SupplierResponse getById(
            @Parameter(description = "Id del fornitore", example = "6763f0c2a1b2c3d4e5f60718")
            @PathVariable String id) {
        SupplierResult result = supplierUseCase.getById(mapper.toQuery(id));
        return mapper.toResponse(result);
    }

    // ----------------------------------------------------------------- POST /

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Crea fornitore")
    @ApiResponse(responseCode = "201", description = "Fornitore creato; header Location valorizzato")
    @ApiResponse(responseCode = "400", description = "Request non valida",
            content = @Content(schema = @Schema(implementation = ValidationErrorResponse.class)))
    @ApiResponse(responseCode = "409", description = "Codice fornitore gia' esistente",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public ResponseEntity<SupplierResponse> create(@Valid @RequestBody CreateSupplierRequest request) {
        SupplierResult result = supplierUseCase.create(mapper.toCommand(request));

        URI location = ServletUriComponentsBuilder.fromCurrentRequestUri()
                .path("/{id}")
                .build(result.id());
        return ResponseEntity.created(location).body(mapper.toResponse(result));
    }

    // ------------------------------------------------------------- PUT /{id}

    @PutMapping(path = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Sostituisce interamente un fornitore")
    @ApiResponse(responseCode = "200", description = "Fornitore aggiornato")
    @ApiResponse(responseCode = "400", description = "Request non valida",
            content = @Content(schema = @Schema(implementation = ValidationErrorResponse.class)))
    @ApiResponse(responseCode = "404", description = "Fornitore inesistente",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "409", description = "Codice gia' usato da un altro fornitore",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public SupplierResponse replace(@PathVariable String id,
                                   @Valid @RequestBody ReplaceSupplierRequest request) {
        SupplierResult result = supplierUseCase.replace(mapper.toCommand(id, request));
        return mapper.toResponse(result);
    }

    // ----------------------------------------------------------- PATCH /{id}

    @PatchMapping(path = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Aggiorna parzialmente un fornitore",
            description = "Solo i campi presenti e non null vengono modificati; categories sostituisce l'elenco.")
    @ApiResponse(responseCode = "200", description = "Fornitore aggiornato")
    @ApiResponse(responseCode = "400", description = "Request non valida",
            content = @Content(schema = @Schema(implementation = ValidationErrorResponse.class)))
    @ApiResponse(responseCode = "404", description = "Fornitore inesistente",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "409", description = "Codice gia' usato da un altro fornitore",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public SupplierResponse patch(@PathVariable String id,
                                 @Valid @RequestBody PatchSupplierRequest request) {
        SupplierResult result = supplierUseCase.patch(mapper.toCommand(id, request));
        return mapper.toResponse(result);
    }

    // ---------------------------------------------------------- DELETE /{id}

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Elimina un fornitore")
    @ApiResponse(responseCode = "204", description = "Fornitore eliminato")
    @ApiResponse(responseCode = "404", description = "Fornitore inesistente",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public void delete(@PathVariable String id) {
        supplierUseCase.delete(mapper.toDeleteCommand(id));
    }
}
