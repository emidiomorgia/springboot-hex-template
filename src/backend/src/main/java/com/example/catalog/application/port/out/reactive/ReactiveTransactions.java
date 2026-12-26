package com.example.catalog.application.port.out.reactive;

import reactor.core.publisher.Mono;

import java.util.function.Supplier;

/**
 * Confine transazionale reattivo, esposto come port.
 * <p>
 * Nello stack bloccante la transazione e' {@code @Transactional} legata al thread. In quello reattivo non c'e'
 * un thread da cui dipendere: la transazione racchiude un {@link Mono}, che si completa solo dopo il commit
 * (o fallisce dopo il rollback). Tutto cio' che si concatena <em>dopo</em> il Mono restituito avviene quindi
 * a transazione confermata: e' cosi' che si pubblicano gli integration event senza {@code TransactionSynchronization}.
 */
public interface ReactiveTransactions {

    <T> Mono<T> inTransaction(Supplier<Mono<T>> work);
}
