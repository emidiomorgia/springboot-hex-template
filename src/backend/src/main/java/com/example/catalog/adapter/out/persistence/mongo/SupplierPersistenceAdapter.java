package com.example.catalog.adapter.out.persistence.mongo;

import com.example.catalog.adapter.out.persistence.mongo.document.SupplierDocument;
import com.example.catalog.adapter.out.persistence.mongo.mapper.SupplierDocumentMapper;
import com.example.catalog.adapter.out.persistence.mongo.repository.SupplierMongoRepository;
import com.example.catalog.application.pagination.PageRequest;
import com.example.catalog.application.pagination.PageResult;
import com.example.catalog.application.port.out.SupplierRepository;
import com.example.catalog.application.port.out.SupplierSearchCriteria;
import com.example.catalog.domain.exception.DuplicateSupplierCodeException;
import com.example.catalog.domain.exception.SupplierNotFoundException;
import com.example.catalog.domain.model.Supplier;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Adapter di uscita (driven adapter): implementa la port {@link SupplierRepository}
 * con Spring Data MongoDB.
 * <p>
 * Flusso di risalita: SupplierDocument  ->  SupplierDocumentMapper  ->  Supplier  ->  application service.
 */
@Repository
@RequiredArgsConstructor
public class SupplierPersistenceAdapter implements SupplierRepository {

    private final SupplierMongoRepository repository;
    private final MongoTemplate mongoTemplate;
    private final SupplierDocumentMapper mapper;

    @Override
    public PageResult<Supplier> search(SupplierSearchCriteria criteria, PageRequest pageRequest) {
        Criteria filter = SupplierQueries.where(criteria);
        var pageable = org.springframework.data.domain.PageRequest.of(
                pageRequest.page(), pageRequest.size(), SupplierQueries.sort(pageRequest));

        List<Supplier> content = mongoTemplate.find(Query.query(filter).with(pageable), SupplierDocument.class)
                .stream()
                .map(mapper::toDomain)
                .toList();
        long total = mongoTemplate.count(Query.query(filter), SupplierDocument.class);
        return new PageResult<>(content, total, pageRequest.page(), pageRequest.size());
    }

    @Override
    public Optional<Supplier> findById(String id) {
        return SupplierQueries.toObjectId(id)
                .flatMap(repository::findById)
                .map(mapper::toDomain);
    }

    @Override
    public boolean existsByCode(String code) {
        return repository.existsByCode(code);
    }

    @Override
    public Supplier save(Supplier supplier) {
        try {
            return mapper.toDomain(supplier.getId() == null ? insert(supplier) : update(supplier));
        } catch (DuplicateKeyException e) {
            throw new DuplicateSupplierCodeException(supplier.getCode());
        }
    }

    private SupplierDocument insert(Supplier supplier) {
        var document = new SupplierDocument();
        mapper.copyToDocument(supplier, document);
        return repository.insert(document); // l'ObjectId viene generato e assegnato al documento
    }

    /** A differenza di JPA non c'e' dirty checking: il documento va riscritto esplicitamente. */
    private SupplierDocument update(Supplier supplier) {
        SupplierDocument document = SupplierQueries.toObjectId(supplier.getId())
                .flatMap(repository::findById)
                .orElseThrow(() -> new SupplierNotFoundException(supplier.getId()));
        mapper.copyToDocument(supplier, document);
        // replace e non save: save ricreerebbe un documento cancellato nel frattempo da un'altra richiesta
        var result = mongoTemplate.replace(Query.query(Criteria.where("id").is(document.getId())), document);
        if (result.getMatchedCount() == 0) {
            throw new SupplierNotFoundException(supplier.getId());
        }
        return document;
    }

    @Override
    public boolean deleteById(String id) {
        return SupplierQueries.toObjectId(id)
                .map(objectId -> repository.removeById(objectId) > 0)
                .orElse(false);
    }
}
