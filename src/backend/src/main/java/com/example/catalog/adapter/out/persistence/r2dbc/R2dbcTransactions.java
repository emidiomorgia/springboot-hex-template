package com.example.catalog.adapter.out.persistence.r2dbc;

import com.example.catalog.application.port.out.reactive.ReactiveTransactions;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.reactive.TransactionalOperator;
import reactor.core.publisher.Mono;

import java.util.function.Supplier;

/**
 * Implementazione della port {@link ReactiveTransactions} su R2DBC. La connessione viaggia nel contesto di Reactor
 * invece che nel thread: il commit avviene quando il lavoro si completa, il rollback se fallisce, e il Mono
 * restituito emette solo dopo.
 */
@Component
@RequiredArgsConstructor
public class R2dbcTransactions implements ReactiveTransactions {

    private final TransactionalOperator operator;

    @Override
    public <T> Mono<T> inTransaction(Supplier<Mono<T>> work) {
        return operator.transactional(Mono.defer(work));
    }
}
