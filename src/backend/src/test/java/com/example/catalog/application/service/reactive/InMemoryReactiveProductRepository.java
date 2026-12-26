package com.example.catalog.application.service.reactive;

import com.example.catalog.application.pagination.PageRequest;
import com.example.catalog.application.pagination.PageResult;
import com.example.catalog.application.pagination.SortDirection;
import com.example.catalog.application.port.out.ProductSearchCriteria;
import com.example.catalog.application.port.out.reactive.ReactiveProductRepository;
import com.example.catalog.application.service.InMemoryProductRepository;
import com.example.catalog.domain.model.Product;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Fake della port reattiva: delega al fake in memoria dello stack bloccante e avvolge i risultati in Mono/Flux.
 * Ogni operazione e' lazy ({@code fromSupplier}, {@code defer}): viene eseguita alla sottoscrizione, come un driver reale.
 */
public class InMemoryReactiveProductRepository implements ReactiveProductRepository {

    private final InMemoryProductRepository delegate = new InMemoryProductRepository();

    @Override
    public Mono<PageResult<Product>> search(ProductSearchCriteria criteria, PageRequest pageRequest) {
        return Mono.fromSupplier(() -> delegate.search(criteria, pageRequest));
    }

    @Override
    public Flux<Product> stream(ProductSearchCriteria criteria, String sortBy, SortDirection direction) {
        return Flux.defer(() -> Flux.fromIterable(
                delegate.search(criteria, new PageRequest(0, Integer.MAX_VALUE, sortBy, direction)).content()));
    }

    @Override
    public Mono<Product> findById(Long id) {
        return Mono.defer(() -> Mono.justOrEmpty(delegate.findById(id)));
    }

    @Override
    public Mono<Boolean> existsBySku(String sku) {
        return Mono.fromSupplier(() -> delegate.existsBySku(sku));
    }

    @Override
    public Mono<Product> save(Product product) {
        return Mono.fromSupplier(() -> delegate.save(product));
    }

    @Override
    public Mono<Boolean> deleteById(Long id) {
        return Mono.fromSupplier(() -> delegate.deleteById(id));
    }

    public int size() {
        return delegate.size();
    }
}
