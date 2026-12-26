package com.example.catalog.application.port.out.reactive;

import com.example.catalog.application.pagination.PageRequest;
import com.example.catalog.application.pagination.PageResult;
import com.example.catalog.application.pagination.SortDirection;
import com.example.catalog.application.port.out.ProductSearchCriteria;
import com.example.catalog.domain.model.Product;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Port di uscita reattiva verso la persistenza dei prodotti: stesso contratto di
 * {@link com.example.catalog.application.port.out.ProductRepository}, con risultati asincroni.
 * Le scritture vanno eseguite dentro {@link ReactiveTransactions#inTransaction}.
 */
public interface ReactiveProductRepository {

    Mono<PageResult<Product>> search(ProductSearchCriteria criteria, PageRequest pageRequest);

    Flux<Product> stream(ProductSearchCriteria criteria, String sortBy, SortDirection direction);

    /** Mono vuoto se il prodotto non esiste. */
    Mono<Product> findById(Long id);

    Mono<Boolean> existsBySku(String sku);

    /** Inserisce se id == null, altrimenti aggiorna. Restituisce lo stato persistito. */
    Mono<Product> save(Product product);

    /** @return true se il record esisteva ed e' stato cancellato */
    Mono<Boolean> deleteById(Long id);
}
