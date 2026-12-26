package com.example.catalog.application.port.out.reactive;

import com.example.catalog.application.pagination.PageRequest;
import com.example.catalog.application.pagination.PageResult;
import com.example.catalog.application.pagination.SortDirection;
import com.example.catalog.application.port.out.SupplierSearchCriteria;
import com.example.catalog.domain.model.Supplier;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Port di uscita reattiva verso la persistenza dei fornitori: stesso contratto di
 * {@link com.example.catalog.application.port.out.SupplierRepository}, con risultati asincroni.
 */
public interface ReactiveSupplierRepository {

    Mono<PageResult<Supplier>> search(SupplierSearchCriteria criteria, PageRequest pageRequest);

    Flux<Supplier> stream(SupplierSearchCriteria criteria, String sortBy, SortDirection direction);

    /** Un id inesistente o non valido per lo store restituisce un Mono vuoto. */
    Mono<Supplier> findById(String id);

    Mono<Boolean> existsByCode(String code);

    /** Inserisce se id == null, altrimenti aggiorna. Codice duplicato: fallisce con DuplicateSupplierCodeException. */
    Mono<Supplier> save(Supplier supplier);

    /** @return true se il documento esisteva ed e' stato cancellato */
    Mono<Boolean> deleteById(String id);
}
