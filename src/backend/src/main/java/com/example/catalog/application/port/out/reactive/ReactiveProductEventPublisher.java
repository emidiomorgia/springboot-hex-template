package com.example.catalog.application.port.out.reactive;

import com.example.catalog.domain.model.Product;
import reactor.core.publisher.Mono;

/**
 * Versione reattiva di {@link com.example.catalog.application.port.out.ProductEventPublisher}.
 * Il chiamante la invoca dopo il commit; il Mono si completa quando il broker ha confermato.
 * Un invio fallito non fa fallire il Mono (il prodotto e' gia' salvato): viene solo loggato.
 */
public interface ReactiveProductEventPublisher {

    Mono<Void> publishCreated(Product product);
}
