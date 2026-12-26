package com.example.catalog.adapter.in.rest.reservation;

import com.example.catalog.adapter.in.rest.reservation.request.AdjustStockRequest;
import com.example.catalog.adapter.in.rest.reservation.request.ChangeReservationRequest;
import com.example.catalog.adapter.in.rest.reservation.request.PatchReservationRequest;
import com.example.catalog.adapter.in.rest.reservation.request.PlaceReservationRequest;
import com.example.catalog.adapter.in.rest.reservation.request.RegisterStockItemRequest;
import com.example.catalog.adapter.in.rest.reservation.request.SearchReservationsRequest;
import com.example.catalog.adapter.in.rest.reservation.request.SearchStockItemsRequest;
import com.example.catalog.adapter.in.rest.reservation.response.ReservationResponse;
import com.example.catalog.adapter.in.rest.reservation.response.StockItemResponse;
import com.example.catalog.adapter.in.rest.response.ErrorResponse;
import com.example.catalog.adapter.in.rest.response.PagedResponse;
import com.example.catalog.adapter.in.rest.response.ValidationErrorResponse;
import com.example.catalog.application.cqs.CommandBus;
import com.example.catalog.application.cqs.QueryBus;
import com.example.catalog.application.reservation.command.AdjustStockCommand;
import com.example.catalog.application.reservation.command.CancelReservationCommand;
import com.example.catalog.application.reservation.query.GetReservationQuery;
import com.example.catalog.application.reservation.query.GetStockItemQuery;
import io.swagger.v3.oas.annotations.Operation;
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

import java.util.UUID;
import java.util.concurrent.CompletionStage;

/**
 * Adapter REST della sezione DDD + CQS: conosce solo i due bus, non gli handler ne' il dominio.
 * <p>
 * I command restituiscono al piu' un id; la rappresentazione nella risposta viene da una query successiva, che
 * legge lo stato confermato.
 * <p>
 * I metodi restituiscono {@link CompletionStage}: il thread della richiesta si libera subito dopo l'invio al bus e
 * Spring MVC scrive la risposta quando lo stage si completa.
 */
@RestController
@RequestMapping(path = "/api/v1/ddd", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Stock reservations (DDD + CQS)", description = "Prenotazioni e giacenze: due aggregati, command/query bus")
@RequiredArgsConstructor
public class StockReservationController {

    private final CommandBus commandBus;
    private final QueryBus queryBus;
    private final ReservationRestMapper mapper;

    // ------------------------------------------------------------ prenotazioni

    @GetMapping("/reservations")
    @Operation(summary = "Ricerca prenotazioni")
    @ApiResponse(responseCode = "200", description = "Pagina di prenotazioni")
    @ApiResponse(responseCode = "400", description = "Parametri non validi",
            content = @Content(schema = @Schema(implementation = ValidationErrorResponse.class)))
    public CompletionStage<PagedResponse<ReservationResponse>> searchReservations(
            @Valid @ParameterObject SearchReservationsRequest request) {
        return queryBus.dispatch(mapper.toQuery(request)).thenApply(mapper::toReservationPage);
    }

    @GetMapping("/reservations/{id}")
    @Operation(summary = "Dettaglio prenotazione")
    @ApiResponse(responseCode = "200", description = "Prenotazione trovata")
    @ApiResponse(responseCode = "404", description = "Prenotazione inesistente",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public CompletionStage<ReservationResponse> getReservation(@PathVariable UUID id) {
        return queryBus.dispatch(new GetReservationQuery(id)).thenApply(mapper::toResponse);
    }

    @PostMapping(path = "/reservations", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Crea prenotazione",
            description = "Salva la prenotazione, impegna la giacenza tramite domain event nella stessa transazione "
                    + "e, dopo il commit, pubblica l'integration event su Kafka.")
    @ApiResponse(responseCode = "201", description = "Prenotazione creata; header Location valorizzato")
    @ApiResponse(responseCode = "400", description = "Request non valida",
            content = @Content(schema = @Schema(implementation = ValidationErrorResponse.class)))
    @ApiResponse(responseCode = "404", description = "Nessuna giacenza per lo SKU",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "409", description = "Giacenza modificata da un'altra richiesta: riprovare",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "422", description = "Quota per cliente superata o merce insufficiente",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public CompletionStage<ResponseEntity<ReservationResponse>> placeReservation(
            @Valid @RequestBody PlaceReservationRequest request) {
        // Letto ora: la richiesta corrente e' legata a questo thread, i passi successivi girano su altri
        var location = ServletUriComponentsBuilder.fromCurrentRequestUri().path("/{id}");
        return commandBus.dispatch(mapper.toCommand(request))
                .thenCompose(this::getReservation)
                .thenApply(body -> ResponseEntity.created(location.build(body.id())).body(body));
    }

    @PutMapping(path = "/reservations/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Sostituisce quantita' e nota della prenotazione")
    @ApiResponse(responseCode = "200", description = "Prenotazione aggiornata")
    @ApiResponse(responseCode = "400", description = "Request non valida",
            content = @Content(schema = @Schema(implementation = ValidationErrorResponse.class)))
    @ApiResponse(responseCode = "404", description = "Prenotazione inesistente",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "409", description = "Modifica concorrente: riprovare",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "422", description = "Quota per cliente superata o merce insufficiente",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public CompletionStage<ReservationResponse> changeReservation(
            @PathVariable UUID id, @Valid @RequestBody ChangeReservationRequest request) {
        return commandBus.dispatch(mapper.toCommand(id, request)).thenCompose(done -> getReservation(id));
    }

    @PatchMapping(path = "/reservations/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Aggiorna parzialmente una prenotazione",
            description = "Solo i campi presenti e non null vengono modificati.")
    @ApiResponse(responseCode = "200", description = "Prenotazione aggiornata")
    @ApiResponse(responseCode = "400", description = "Request non valida",
            content = @Content(schema = @Schema(implementation = ValidationErrorResponse.class)))
    @ApiResponse(responseCode = "404", description = "Prenotazione inesistente",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "409", description = "Modifica concorrente: riprovare",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "422", description = "Quota per cliente superata o merce insufficiente",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public CompletionStage<ReservationResponse> patchReservation(
            @PathVariable UUID id, @Valid @RequestBody PatchReservationRequest request) {
        return commandBus.dispatch(mapper.toCommand(id, request)).thenCompose(done -> getReservation(id));
    }

    @DeleteMapping("/reservations/{id}")
    @Operation(summary = "Annulla una prenotazione", description = "Elimina la prenotazione e libera la giacenza.")
    @ApiResponse(responseCode = "204", description = "Prenotazione annullata")
    @ApiResponse(responseCode = "404", description = "Prenotazione inesistente",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "409", description = "Modifica concorrente: riprovare",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public CompletionStage<ResponseEntity<Void>> cancelReservation(@PathVariable UUID id) {
        return commandBus.dispatch(new CancelReservationCommand(id))
                .thenApply(done -> ResponseEntity.noContent().build());
    }

    // ---------------------------------------------------------------- giacenze

    @GetMapping("/stock-items")
    @Operation(summary = "Elenco giacenze", description = "Lista paginata in ordine di SKU.")
    @ApiResponse(responseCode = "200", description = "Pagina di giacenze")
    @ApiResponse(responseCode = "400", description = "Parametri non validi",
            content = @Content(schema = @Schema(implementation = ValidationErrorResponse.class)))
    public CompletionStage<PagedResponse<StockItemResponse>> searchStockItems(
            @Valid @ParameterObject SearchStockItemsRequest request) {
        return queryBus.dispatch(mapper.toQuery(request)).thenApply(mapper::toStockItemPage);
    }

    @PostMapping(path = "/stock-items", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Registra la giacenza di uno SKU")
    @ApiResponse(responseCode = "201", description = "Giacenza registrata")
    @ApiResponse(responseCode = "400", description = "Request non valida",
            content = @Content(schema = @Schema(implementation = ValidationErrorResponse.class)))
    @ApiResponse(responseCode = "409", description = "SKU gia' registrato",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public CompletionStage<StockItemResponse> registerStockItem(@Valid @RequestBody RegisterStockItemRequest request) {
        return commandBus.dispatch(mapper.toCommand(request)).thenCompose(done -> getStockItem(request.sku()));
    }

    @PatchMapping(path = "/stock-items/{sku}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Rettifica la giacenza fisica")
    @ApiResponse(responseCode = "200", description = "Giacenza aggiornata")
    @ApiResponse(responseCode = "400", description = "Request non valida",
            content = @Content(schema = @Schema(implementation = ValidationErrorResponse.class)))
    @ApiResponse(responseCode = "404", description = "SKU inesistente",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "409", description = "Modifica concorrente: riprovare",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "422", description = "Valore inferiore alla quantita' gia' impegnata",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public CompletionStage<StockItemResponse> adjustStock(
            @PathVariable String sku, @Valid @RequestBody AdjustStockRequest request) {
        return commandBus.dispatch(new AdjustStockCommand(sku, request.onHand()))
                .thenCompose(done -> getStockItem(sku));
    }

    // ----------------------------------------------------------------- support

    private CompletionStage<StockItemResponse> getStockItem(String sku) {
        return queryBus.dispatch(new GetStockItemQuery(sku)).thenApply(mapper::toResponse);
    }
}
