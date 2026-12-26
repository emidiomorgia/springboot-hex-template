package com.example.catalog.application.service.reactive;

import com.example.catalog.application.command.CreateSupplierCommand;
import com.example.catalog.application.command.DeleteSupplierCommand;
import com.example.catalog.application.command.PatchSupplierCommand;
import com.example.catalog.application.command.ReplaceSupplierCommand;
import com.example.catalog.application.dto.SupplierResult;
import com.example.catalog.application.mapper.SupplierCommandMapper;
import com.example.catalog.application.mapper.SupplierResultMapper;
import com.example.catalog.application.pagination.PageRequest;
import com.example.catalog.application.pagination.PageResult;
import com.example.catalog.application.port.in.reactive.ReactiveSupplierUseCase;
import com.example.catalog.application.port.out.SupplierSearchCriteria;
import com.example.catalog.application.port.out.reactive.ReactiveSupplierRepository;
import com.example.catalog.application.query.GetSupplierByIdQuery;
import com.example.catalog.application.query.SearchSuppliersQuery;
import com.example.catalog.domain.exception.DuplicateSupplierCodeException;
import com.example.catalog.domain.exception.SupplierNotFoundException;
import com.example.catalog.domain.model.Supplier;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Clock;

/**
 * Versione reattiva di {@link com.example.catalog.application.service.SupplierApplicationService}.
 * Come nello stack bloccante niente transazioni: ogni caso d'uso scrive un solo documento MongoDB.
 */
@Service
@RequiredArgsConstructor
public class ReactiveSupplierApplicationService implements ReactiveSupplierUseCase {

    private final ReactiveSupplierRepository supplierRepository;
    private final SupplierCommandMapper commandMapper;
    private final SupplierResultMapper resultMapper;
    private final Clock clock;

    // ---------------------------------------------------------------- query

    @Override
    public Mono<PageResult<SupplierResult>> search(SearchSuppliersQuery query) {
        var pageRequest = new PageRequest(query.page(), query.size(), query.sortBy(), query.direction());
        return supplierRepository.search(criteria(query), pageRequest)
                .map(page -> page.map(resultMapper::toResult));
    }

    @Override
    public Flux<SupplierResult> stream(SearchSuppliersQuery query) {
        return supplierRepository.stream(criteria(query), query.sortBy(), query.direction())
                .map(resultMapper::toResult);
    }

    @Override
    public Mono<SupplierResult> getById(GetSupplierByIdQuery query) {
        return load(query.id()).map(resultMapper::toResult);
    }

    // -------------------------------------------------------------- command

    @Override
    public Mono<SupplierResult> create(CreateSupplierCommand command) {
        return supplierRepository.existsByCode(command.code())
                .flatMap(exists -> exists
                        ? Mono.error(new DuplicateSupplierCodeException(command.code()))
                        : supplierRepository.save(commandMapper.toNewSupplier(command, clock.instant())))
                .map(resultMapper::toResult);
    }

    @Override
    public Mono<SupplierResult> replace(ReplaceSupplierCommand command) {
        return load(command.id())
                .delayUntil(supplier -> ensureCodeAvailable(supplier, command.code()))
                .doOnNext(supplier -> commandMapper.replace(command, clock.instant(), supplier))
                .flatMap(supplierRepository::save)
                .map(resultMapper::toResult);
    }

    @Override
    public Mono<SupplierResult> patch(PatchSupplierCommand command) {
        return load(command.id())
                .delayUntil(supplier -> command.code() == null
                        ? Mono.empty()
                        : ensureCodeAvailable(supplier, command.code()))
                .doOnNext(supplier -> commandMapper.patch(command, clock.instant(), supplier))
                .flatMap(supplierRepository::save)
                .map(resultMapper::toResult);
    }

    @Override
    public Mono<Void> delete(DeleteSupplierCommand command) {
        return supplierRepository.deleteById(command.id())
                .flatMap(deleted -> deleted ? Mono.empty() : Mono.error(new SupplierNotFoundException(command.id())));
    }

    // -------------------------------------------------------------- support

    private static SupplierSearchCriteria criteria(SearchSuppliersQuery query) {
        return new SupplierSearchCriteria(query.name(), query.country(), query.category(), query.active());
    }

    private Mono<Supplier> load(String id) {
        return supplierRepository.findById(id)
                .switchIfEmpty(Mono.error(() -> new SupplierNotFoundException(id)));
    }

    private Mono<Void> ensureCodeAvailable(Supplier current, String requestedCode) {
        if (current.getCode().equals(requestedCode)) {
            return Mono.empty();
        }
        return supplierRepository.existsByCode(requestedCode)
                .flatMap(exists -> exists ? Mono.error(new DuplicateSupplierCodeException(requestedCode)) : Mono.empty());
    }
}
