package com.example.catalog.application.port.in.reactive;

import com.example.catalog.application.command.CreateProductCommand;
import com.example.catalog.application.command.DeleteProductCommand;
import com.example.catalog.application.command.PatchProductCommand;
import com.example.catalog.application.command.ReplaceProductCommand;
import com.example.catalog.application.dto.ProductResult;
import com.example.catalog.application.pagination.PageResult;
import com.example.catalog.application.query.GetProductByIdQuery;
import com.example.catalog.application.query.SearchProductsQuery;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Versione reattiva di {@link com.example.catalog.application.port.in.ProductUseCase}: stessi command,
 * query e result, ma ogni operazione restituisce un {@link Mono} (un solo valore, o un fallimento, in futuro).
 * Niente viene eseguito finche' qualcuno non si sottoscrive (lo fa WebFlux quando il controller restituisce il Mono).
 */
public interface ReactiveProductUseCase {

    Mono<PageResult<ProductResult>> search(SearchProductsQuery query);

    /** Flusso di tutti i prodotti che soddisfano i filtri, nell'ordine richiesto; la paginazione e' ignorata. */
    Flux<ProductResult> stream(SearchProductsQuery query);

    Mono<ProductResult> getById(GetProductByIdQuery query);

    Mono<ProductResult> create(CreateProductCommand command);

    Mono<ProductResult> replace(ReplaceProductCommand command);

    Mono<ProductResult> patch(PatchProductCommand command);

    Mono<Void> delete(DeleteProductCommand command);
}
