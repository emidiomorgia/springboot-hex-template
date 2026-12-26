package com.example.catalog.adapter.out.persistence.mongo.reactive;

import com.example.catalog.adapter.out.persistence.mongo.document.SupplierDocument;
import com.example.catalog.adapter.out.persistence.mongo.mapper.SupplierDocumentMapper;
import com.example.catalog.adapter.out.persistence.mongo.reactive.repository.ReactiveSupplierMongoRepository;
import com.example.catalog.domain.exception.DuplicateSupplierCodeException;
import com.example.catalog.domain.exception.SupplierNotFoundException;
import com.example.catalog.domain.model.Supplier;
import com.mongodb.client.result.UpdateResult;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.ReactiveMongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Unit test dell'adapter reattivo: casi difficili da riprodurre su un MongoDB reale. Mapper reale, il resto mock. */
@ExtendWith(MockitoExtension.class)
class ReactiveSupplierPersistenceAdapterUnitTest {

    private static final Instant T0 = Instant.parse("2026-01-01T10:00:00Z");
    private static final Instant T1 = Instant.parse("2026-01-02T10:00:00Z");

    @Mock
    ReactiveSupplierMongoRepository repository;
    @Mock
    ReactiveMongoTemplate mongoTemplate;

    private ReactiveSupplierPersistenceAdapter adapter;

    @BeforeEach
    void setUp() {
        adapter = new ReactiveSupplierPersistenceAdapter(repository, mongoTemplate,
                Mappers.getMapper(SupplierDocumentMapper.class));
    }

    private static Supplier supplier(String id) {
        return new Supplier(id, "SUP-1", "Periferiche Srl", "a@b.it", "FR", List.of("video"), true, T1, T1);
    }

    private SupplierDocument stored(ObjectId id, long matchedOnReplace) {
        var document = new SupplierDocument();
        document.setId(id);
        document.setCode("OLD");
        document.setCreatedAt(T0);
        when(repository.findById(id)).thenReturn(Mono.just(document));
        when(mongoTemplate.replace(any(Query.class), eq(document)))
                .thenReturn(Mono.just(UpdateResult.acknowledged(matchedOnReplace, matchedOnReplace, null)));
        return document;
    }

    @Test
    void update_rewrites_document_and_keeps_created_at() {
        ObjectId id = new ObjectId();
        SupplierDocument document = stored(id, 1);

        Supplier saved = adapter.save(supplier(id.toHexString())).block();

        assertEquals("SUP-1", document.getCode());
        assertEquals(T0, saved.getCreatedAt());
        assertEquals(T1, saved.getUpdatedAt());
    }

    @Test
    void document_deleted_between_read_and_write_is_not_recreated() {
        ObjectId id = new ObjectId();
        stored(id, 0);

        StepVerifier.create(adapter.save(supplier(id.toHexString()))).verifyError(SupplierNotFoundException.class);
    }

    @Test
    void malformed_id_never_reaches_mongodb() {
        StepVerifier.create(adapter.findById("malformed")).verifyComplete();
        StepVerifier.create(adapter.deleteById("malformed")).expectNext(false).verifyComplete();
        StepVerifier.create(adapter.save(supplier("malformed"))).verifyError(SupplierNotFoundException.class);

        verifyNoInteractions(repository, mongoTemplate);
    }

    @Test
    void only_duplicate_key_errors_are_translated() {
        when(repository.insert(any(SupplierDocument.class)))
                .thenReturn(Mono.error(new DuplicateKeyException("E11000")))
                .thenReturn(Mono.error(new DataIntegrityViolationException("validation failed")));

        StepVerifier.create(adapter.save(supplier(null))).verifyError(DuplicateSupplierCodeException.class);
        StepVerifier.create(adapter.save(supplier(null))).verifyError(DataIntegrityViolationException.class);
    }
}
