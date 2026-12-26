package com.example.catalog.application.service.reactive;

import com.example.catalog.application.pagination.PageRequest;
import com.example.catalog.application.pagination.PageResult;
import com.example.catalog.application.pagination.SortDirection;
import com.example.catalog.application.port.out.SupplierSearchCriteria;
import com.example.catalog.application.port.out.reactive.ReactiveSupplierRepository;
import com.example.catalog.application.service.InMemorySupplierRepository;
import com.example.catalog.domain.model.Supplier;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Fake della port reattiva: delega al fake in memoria dello stack bloccante e avvolge i risultati in Mono/Flux.
 * Ogni operazione e' lazy ({@code fromSupplier}, {@code defer}): viene eseguita alla sottoscrizione, come un driver reale.
 */
public class InMemoryReactiveSupplierRepository implements ReactiveSupplierRepository {

    private final InMemorySupplierRepository delegate = new InMemorySupplierRepository();

    @Override
    public Mono<PageResult<Supplier>> search(SupplierSearchCriteria criteria, PageRequest pageRequest) {
        return Mono.fromSupplier(() -> delegate.search(criteria, pageRequest));
    }

    @Override
    public Flux<Supplier> stream(SupplierSearchCriteria criteria, String sortBy, SortDirection direction) {
        return Flux.defer(() -> Flux.fromIterable(
                delegate.search(criteria, new PageRequest(0, Integer.MAX_VALUE, sortBy, direction)).content()));
    }

    @Override
    public Mono<Supplier> findById(String id) {
        return Mono.defer(() -> Mono.justOrEmpty(delegate.findById(id)));
    }

    @Override
    public Mono<Boolean> existsByCode(String code) {
        return Mono.fromSupplier(() -> delegate.existsByCode(code));
    }

    @Override
    public Mono<Supplier> save(Supplier supplier) {
        return Mono.fromSupplier(() -> delegate.save(supplier));
    }

    @Override
    public Mono<Boolean> deleteById(String id) {
        return Mono.fromSupplier(() -> delegate.deleteById(id));
    }

    public int size() {
        return delegate.size();
    }
}
