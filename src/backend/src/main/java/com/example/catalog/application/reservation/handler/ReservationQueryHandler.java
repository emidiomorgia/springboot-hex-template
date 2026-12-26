package com.example.catalog.application.reservation.handler;

import com.example.catalog.application.reservation.port.ReservationReadRepository;
import com.example.catalog.application.reservation.query.GetReservationQuery;
import com.example.catalog.application.reservation.query.GetStockItemQuery;
import com.example.catalog.application.reservation.query.SearchReservationsQuery;
import com.example.catalog.application.reservation.query.SearchStockItemsQuery;
import com.example.catalog.domain.reservation.exception.ReservationNotFoundException;
import com.example.catalog.domain.reservation.exception.StockItemNotFoundException;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import lombok.RequiredArgsConstructor;

/** Application service, lato query: legge le view, non carica aggregati e non scrive. */
@Service
@RequiredArgsConstructor
public class ReservationQueryHandler {

    private final ReservationReadRepository readRepository;

    @EventListener
    public void on(GetReservationQuery query) {
        query.reply(readRepository.findReservation(query.getId())
                .orElseThrow(() -> new ReservationNotFoundException(query.getId())));
    }

    @EventListener
    public void on(SearchReservationsQuery query) {
        query.reply(readRepository.searchReservations(query.getSku(), query.getCustomerCode(), query.getPage()));
    }

    @EventListener
    public void on(GetStockItemQuery query) {
        query.reply(readRepository.findStockItem(query.getSku())
                .orElseThrow(() -> new StockItemNotFoundException(query.getSku())));
    }

    @EventListener
    public void on(SearchStockItemsQuery query) {
        query.reply(readRepository.searchStockItems(query.getSku(), query.getPage()));
    }
}
