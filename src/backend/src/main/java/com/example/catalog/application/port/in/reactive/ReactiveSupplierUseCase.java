package com.example.catalog.application.port.in.reactive;

import com.example.catalog.application.command.CreateSupplierCommand;
import com.example.catalog.application.command.DeleteSupplierCommand;
import com.example.catalog.application.command.PatchSupplierCommand;
import com.example.catalog.application.command.ReplaceSupplierCommand;
import com.example.catalog.application.dto.SupplierResult;
import com.example.catalog.application.pagination.PageResult;
import com.example.catalog.application.query.GetSupplierByIdQuery;
import com.example.catalog.application.query.SearchSuppliersQuery;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** Versione reattiva di {@link com.example.catalog.application.port.in.SupplierUseCase}. */
public interface ReactiveSupplierUseCase {

    Mono<PageResult<SupplierResult>> search(SearchSuppliersQuery query);

    /** Flusso di tutti i fornitori che soddisfano i filtri, nell'ordine richiesto; la paginazione e' ignorata. */
    Flux<SupplierResult> stream(SearchSuppliersQuery query);

    Mono<SupplierResult> getById(GetSupplierByIdQuery query);

    Mono<SupplierResult> create(CreateSupplierCommand command);

    Mono<SupplierResult> replace(ReplaceSupplierCommand command);

    Mono<SupplierResult> patch(PatchSupplierCommand command);

    Mono<Void> delete(DeleteSupplierCommand command);
}
