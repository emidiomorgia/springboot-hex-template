package com.example.catalog.adapter.out.persistence.mongo.reactive.repository;

import com.example.catalog.adapter.out.persistence.mongo.document.SupplierDocument;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.repository.ReactiveMongoRepository;
import reactor.core.publisher.Mono;

/** Repository tecnico reattivo, sulla stessa collection dello stack bloccante. */
public interface ReactiveSupplierMongoRepository extends ReactiveMongoRepository<SupplierDocument, ObjectId> {

    Mono<Boolean> existsByCode(String code);

    /** @return numero di documenti cancellati (0 o 1) */
    Mono<Long> removeById(ObjectId id);
}
