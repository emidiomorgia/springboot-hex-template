package com.example.catalog.application.reservation.handler;

import com.example.catalog.application.reservation.command.AdjustStockCommand;
import com.example.catalog.application.reservation.command.CancelReservationCommand;
import com.example.catalog.application.reservation.command.ChangeReservationCommand;
import com.example.catalog.application.reservation.command.PatchReservationCommand;
import com.example.catalog.application.reservation.command.PlaceReservationCommand;
import com.example.catalog.application.reservation.command.RegisterStockItemCommand;
import com.example.catalog.domain.reservation.ReservationPolicy;
import com.example.catalog.domain.reservation.StockItem;
import com.example.catalog.domain.reservation.StockItemRepository;
import com.example.catalog.domain.reservation.StockReservation;
import com.example.catalog.domain.reservation.StockReservationRepository;
import com.example.catalog.domain.reservation.exception.DuplicateStockItemException;
import com.example.catalog.domain.reservation.exception.ReservationNotFoundException;
import com.example.catalog.domain.reservation.exception.StockItemNotFoundException;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import lombok.RequiredArgsConstructor;

import java.time.Clock;
import java.util.UUID;

/**
 * Application service, lato command: un metodo per command, invocato dal command bus su un thread diverso dal
 * chiamante ma nella transazione aperta dal bus.
 * <p>
 * Ogni command sulle prenotazioni modifica solo {@link StockReservation}. La giacenza cambia in reazione al
 * domain event, in {@link ReservationDomainEventHandler}.
 */
@Service
@RequiredArgsConstructor
public class ReservationCommandHandler {

    private final StockReservationRepository reservations;
    private final StockItemRepository stockItems;
    private final ReservationPolicy policy;
    private final Clock clock;

    // --------------------------------------------------------- StockReservation

    @EventListener
    public void on(PlaceReservationCommand command) {
        var reservation = StockReservation.place(UUID.randomUUID(), command.getSku(), command.getCustomerCode(),
                command.getQuantity(), command.getNote(), policy, clock.instant());
        reservations.save(reservation);
        command.reply(reservation.getId());
    }

    @EventListener
    public void on(ChangeReservationCommand command) {
        var reservation = load(command.getId());
        reservation.change(command.getQuantity(), command.getNote(), policy, clock.instant());
        reservations.save(reservation);
        command.reply(null);
    }

    @EventListener
    public void on(PatchReservationCommand command) {
        var reservation = load(command.getId());
        int quantity = command.getQuantity() == null ? reservation.getQuantity() : command.getQuantity();
        String note = command.getNote() == null ? reservation.getNote() : command.getNote();
        reservation.change(quantity, note, policy, clock.instant());
        reservations.save(reservation);
        command.reply(null);
    }

    @EventListener
    public void on(CancelReservationCommand command) {
        var reservation = load(command.getId());
        reservation.cancel(clock.instant());
        reservations.delete(reservation);
        command.reply(null);
    }

    // ---------------------------------------------------------------- StockItem

    @EventListener
    public void on(RegisterStockItemCommand command) {
        if (stockItems.findBySku(command.getSku()).isPresent()) {
            throw new DuplicateStockItemException(command.getSku());
        }
        stockItems.save(StockItem.register(
                command.getSku(), command.getProductName(), command.getOnHand(), clock.instant()));
        command.reply(null);
    }

    @EventListener
    public void on(AdjustStockCommand command) {
        var stockItem = stockItems.findBySku(command.getSku())
                .orElseThrow(() -> new StockItemNotFoundException(command.getSku()));
        stockItem.adjustOnHand(command.getOnHand(), clock.instant());
        stockItems.save(stockItem);
        command.reply(null);
    }

    private StockReservation load(UUID id) {
        return reservations.findById(id).orElseThrow(() -> new ReservationNotFoundException(id));
    }
}
