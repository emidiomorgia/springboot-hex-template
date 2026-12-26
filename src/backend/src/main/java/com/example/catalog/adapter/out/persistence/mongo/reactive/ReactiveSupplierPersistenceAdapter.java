package com.example.catalog.adapter.out.persistence.mongo.reactive;

import com.example.catalog.adapter.out.persistence.mongo.SupplierQueries;
import com.example.catalog.adapter.out.persistence.mongo.document.SupplierDocument;
import com.example.catalog.adapter.out.persistence.mongo.mapper.SupplierDocumentMapper;
import com.example.catalog.adapter.out.persistence.mongo.reactive.repository.ReactiveSupplierMongoRepository;
import com.example.catalog.application.pagination.PageRequest;
import com.example.catalog.application.pagination.PageResult;
import com.example.catalog.application.pagination.SortDirection;
import com.example.catalog.application.port.out.SupplierSearchCriteria;
import com.example.catalog.application.port.out.reactive.ReactiveSupplierRepository;
import com.example.catalog.domain.exception.DuplicateSupplierCodeException;
import com.example.catalog.domain.exception.SupplierNotFoundException;
import com.example.catalog.domain.model.Supplier;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.ReactiveMongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Driven adapter reattivo: implementa {@link ReactiveSupplierRepository} con Spring Data MongoDB reattivo sulla stessa
 * collection dell'adapter bloccante. Stessi filtri e ordinamenti ({@link SupplierQueries}), stesso mapper.
 */
@Repository
@RequiredArgsConstructor
public class ReactiveSupplierPersistenceAdapter implements ReactiveSupplierRepository {

    private final ReactiveSupplierMongoRepository repository;
    private final ReactiveMongoTemplate mongoTemplate;
    private final SupplierDocumentMapper mapper;

    /** Lista e conteggio partono in parallelo. */
    @Override
    public Mono<PageResult<Supplier>> search(SupplierSearchCriteria criteria, PageRequest pageRequest) {
        Criteria filter = SupplierQueries.where(criteria);
        var pageable = org.springframework.data.domain.PageRequest.of(
                pageRequest.page(), pageRequest.size(), SupplierQueries.sort(pageRequest));
        return Mono.zip(
                mongoTemplate.find(Query.query(filter).with(pageable), SupplierDocument.class)
                        .map(mapper::toDomain)
                        .collectList(),
                mongoTemplate.count(Query.query(filter), SupplierDocument.class),
                (content, total) -> new PageResult<>(content, total, pageRequest.page(), pageRequest.size()));
    }

    /** I documenti arrivano dal cursore MongoDB man mano, al ritmo di chi li consuma (backpressure). */
    @Override
    public Flux<Supplier> stream(SupplierSearchCriteria criteria, String sortBy, SortDirection direction) {
        var sort = SupplierQueries.sort(new PageRequest(0, 1, sortBy, direction));
        return mongoTemplate.find(Query.query(SupplierQueries.where(criteria)).with(sort), SupplierDocument.class)
                .map(mapper::toDomain);
    }

    @Override
    public Mono<Supplier> findById(String id) {
        return findDocument(id).map(mapper::toDomain);
    }

    @Override
    public Mono<Boolean> existsByCode(String code) {
        return repository.existsByCode(code);
    }

    @Override
    public Mono<Supplier> save(Supplier supplier) {
        return (supplier.getId() == null ? insert(supplier) : update(supplier))
                .onErrorMap(DuplicateKeyException.class, e -> new DuplicateSupplierCodeException(supplier.getCode()))
                .map(mapper::toDomain);
    }

    private Mono<SupplierDocument> insert(Supplier supplier) {
        var document = new SupplierDocument();
        mapper.copyToDocument(supplier, document);
        return repository.insert(document); // l'ObjectId viene generato e assegnato al documento
    }

    private Mono<SupplierDocument> update(Supplier supplier) {
        return findDocument(supplier.getId())
                .doOnNext(document -> mapper.copyToDocument(supplier, document))
                // replace e non save: save ricreerebbe un documento cancellato nel frattempo da un'altra richiesta
                .filterWhen(document -> mongoTemplate
                        .replace(Query.query(Criteria.where("id").is(document.getId())), document)
                        .map(result -> result.getMatchedCount() > 0))
                .switchIfEmpty(Mono.error(() -> new SupplierNotFoundException(supplier.getId())));
    }

    @Override
    public Mono<Boolean> deleteById(String id) {
        return SupplierQueries.toObjectId(id)
                .map(objectId -> repository.removeById(objectId).map(deleted -> deleted > 0))
                .orElse(Mono.just(false));
    }

    /** Id non valido: nessuna query, il documento non puo' esistere. */
    private Mono<SupplierDocument> findDocument(String id) {
        return SupplierQueries.toObjectId(id)
                .map(repository::findById)
                .orElse(Mono.empty());
    }
}
