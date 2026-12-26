package com.example.catalog.adapter.out.persistence.mongo.repository;

import com.example.catalog.adapter.out.persistence.mongo.document.SupplierDocument;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.repository.MongoRepository;

/**
 * Repository tecnico Spring Data, usato solo dall'adapter.
 * Non va confuso con la port {@code SupplierRepository} dell'application layer.
 */
public interface SupplierMongoRepository extends MongoRepository<SupplierDocument, ObjectId> {

    boolean existsByCode(String code);

    /** @return numero di documenti cancellati (0 o 1); {@code deleteById} non dice se il documento esisteva */
    long removeById(ObjectId id);
}
