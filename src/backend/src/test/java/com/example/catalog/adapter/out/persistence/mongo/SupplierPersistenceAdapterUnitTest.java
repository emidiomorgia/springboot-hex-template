package com.example.catalog.adapter.out.persistence.mongo;

import com.example.catalog.adapter.out.persistence.mongo.document.SupplierDocument;
import com.example.catalog.adapter.out.persistence.mongo.mapper.SupplierDocumentMapper;
import com.example.catalog.adapter.out.persistence.mongo.repository.SupplierMongoRepository;
import com.example.catalog.application.pagination.PageRequest;
import com.example.catalog.application.pagination.PageResult;
import com.example.catalog.application.pagination.SortDirection;
import com.example.catalog.application.port.out.SupplierSearchCriteria;
import com.example.catalog.domain.exception.DuplicateSupplierCodeException;
import com.example.catalog.domain.exception.SupplierNotFoundException;
import com.example.catalog.domain.model.Supplier;
import com.mongodb.client.result.UpdateResult;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Unit test del driven adapter MongoDB: nessuno Spring, nessun MongoDB.
 * <p>
 * Repository e template sono mock, il mapper MapStruct e' reale. Si verifica la logica propria dell'adapter:
 * paginazione, conversione String &lt;-&gt; ObjectId, insert vs update, traduzione dell'errore di chiave duplicata.
 * La correttezza delle query su MongoDB e' verificata da {@link SupplierPersistenceAdapterTest}.
 */
@ExtendWith(MockitoExtension.class)
class SupplierPersistenceAdapterUnitTest {

    private static final Instant T0 = Instant.parse("2026-01-01T10:00:00Z");
    private static final Instant T1 = Instant.parse("2026-01-02T10:00:00Z");

    @Mock
    SupplierMongoRepository repository;
    @Mock
    MongoTemplate mongoTemplate;

    private SupplierPersistenceAdapter adapter;

    @BeforeEach
    void setUp() {
        adapter = new SupplierPersistenceAdapter(repository, mongoTemplate,
                Mappers.getMapper(SupplierDocumentMapper.class));
    }

    private static SupplierDocument document(ObjectId id, String code, String name) {
        var d = new SupplierDocument();
        d.setId(id);
        d.setCode(code);
        d.setName(name);
        d.setEmail(code.toLowerCase() + "@example.com");
        d.setCountry("IT");
        d.setCategories(new ArrayList<>(List.of("audio")));
        d.setActive(true);
        d.setCreatedAt(T0);
        d.setUpdatedAt(T0);
        return d;
    }

    private static Supplier supplier(String id, Instant createdAt, Instant updatedAt) {
        return new Supplier(id, "SUP-1", "Periferiche Srl", "a@b.it", "FR",
                new ArrayList<>(List.of("video")), false, createdAt, updatedAt);
    }

    @Test
    void search_applies_page_and_sort_and_maps_documents_with_total() {
        ObjectId id1 = new ObjectId();
        when(mongoTemplate.find(any(Query.class), eq(SupplierDocument.class)))
                .thenReturn(List.of(document(id1, "A-1", "Primo"), document(new ObjectId(), "A-2", "Secondo")));
        when(mongoTemplate.count(any(Query.class), eq(SupplierDocument.class))).thenReturn(42L);

        PageResult<Supplier> page = adapter.search(new SupplierSearchCriteria(null, null, null, null),
                new PageRequest(2, 10, "name", SortDirection.ASC));

        var query = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate).find(query.capture(), eq(SupplierDocument.class));
        assertEquals(20, query.getValue().getSkip());
        assertEquals(10, query.getValue().getLimit());
        assertEquals(new Document("name", 1).append("id", 1), query.getValue().getSortObject());

        assertEquals(42, page.totalElements());
        assertEquals(5, page.totalPages());
        assertEquals(List.of("A-1", "A-2"), page.content().stream().map(Supplier::getCode).toList());
        assertEquals(id1.toHexString(), page.content().get(0).getId());
    }

    @Nested
    @DisplayName("save")
    class Save {

        @Test
        void insert_persists_new_document_and_returns_generated_id() {
            ObjectId generated = new ObjectId();
            when(repository.insert(any(SupplierDocument.class))).thenAnswer(inv -> {
                SupplierDocument d = inv.getArgument(0);
                d.setId(generated); // simula MongoDB
                return d;
            });

            Supplier saved = adapter.save(supplier(null, T0, T0));

            var captor = ArgumentCaptor.forClass(SupplierDocument.class);
            verify(repository).insert(captor.capture());
            verifyNoInteractions(mongoTemplate);
            assertEquals("SUP-1", captor.getValue().getCode());
            assertEquals(List.of("video"), captor.getValue().getCategories());
            assertEquals(T0, captor.getValue().getCreatedAt());
            assertEquals(generated.toHexString(), saved.getId());
        }

        @Test
        void update_rewrites_existing_document_and_keeps_created_at() {
            ObjectId id = new ObjectId();
            SupplierDocument stored = document(id, "OLD", "Vecchio");
            when(repository.findById(id)).thenReturn(Optional.of(stored));
            when(mongoTemplate.replace(any(Query.class), eq(stored))).thenReturn(UpdateResult.acknowledged(1, 1L, null));

            Supplier saved = adapter.save(supplier(id.toHexString(), T1, T1));

            verify(repository, never()).insert(any(SupplierDocument.class));
            assertEquals(id, stored.getId());
            assertEquals("SUP-1", stored.getCode());
            assertEquals("FR", stored.getCountry());
            assertEquals(List.of("video"), stored.getCategories());
            assertEquals(T0, stored.getCreatedAt());
            assertEquals(T1, stored.getUpdatedAt());
            assertEquals(T0, saved.getCreatedAt());
        }

        @Test
        void update_of_missing_document_throws() {
            ObjectId id = new ObjectId();
            when(repository.findById(id)).thenReturn(Optional.empty());

            var ex = assertThrows(SupplierNotFoundException.class,
                    () -> adapter.save(supplier(id.toHexString(), T0, T0)));

            assertEquals(id.toHexString(), ex.getSupplierId());
            verifyNoInteractions(mongoTemplate);
        }

        @Test
        void document_deleted_between_read_and_write_is_not_recreated() {
            ObjectId id = new ObjectId();
            SupplierDocument stored = document(id, "OLD", "Vecchio");
            when(repository.findById(id)).thenReturn(Optional.of(stored));
            when(mongoTemplate.replace(any(Query.class), eq(stored))).thenReturn(UpdateResult.acknowledged(0, 0L, null));

            assertThrows(SupplierNotFoundException.class, () -> adapter.save(supplier(id.toHexString(), T0, T0)));
        }

        @Test
        void update_with_malformed_id_throws_not_found_without_querying() {
            assertThrows(SupplierNotFoundException.class, () -> adapter.save(supplier("not-an-object-id", T0, T0)));
            verifyNoInteractions(repository, mongoTemplate);
        }

        @Test
        void duplicate_key_error_is_translated() {
            when(repository.insert(any(SupplierDocument.class))).thenThrow(new DuplicateKeyException("E11000"));

            var ex = assertThrows(DuplicateSupplierCodeException.class, () -> adapter.save(supplier(null, T0, T0)));
            assertEquals("SUP-1", ex.getCode());
        }

        @Test
        void other_write_errors_are_propagated() {
            when(repository.insert(any(SupplierDocument.class)))
                    .thenThrow(new DataIntegrityViolationException("validation failed"));

            assertThrows(DataIntegrityViolationException.class, () -> adapter.save(supplier(null, T0, T0)));
        }
    }

    @Nested
    @DisplayName("findById / existsByCode / deleteById")
    class Lookup {

        @Test
        void find_by_id_converts_string_to_object_id() {
            ObjectId id = new ObjectId();
            when(repository.findById(id)).thenReturn(Optional.of(document(id, "A-1", "Primo")));

            Supplier supplier = adapter.findById(id.toHexString()).orElseThrow();

            assertEquals(id.toHexString(), supplier.getId());
            assertEquals("A-1", supplier.getCode());
        }

        @Test
        void find_by_malformed_id_returns_empty_without_querying() {
            assertTrue(adapter.findById("42").isEmpty());
            assertTrue(adapter.findById(null).isEmpty());
            verifyNoInteractions(repository);
        }

        @Test
        void exists_by_code_delegates_result() {
            when(repository.existsByCode("A-1")).thenReturn(true);

            assertTrue(adapter.existsByCode("A-1"));
        }

        @Test
        void delete_by_id_delegates_and_tolerates_malformed_id() {
            ObjectId id = new ObjectId();
            when(repository.removeById(id)).thenReturn(1L);

            assertTrue(adapter.deleteById(id.toHexString()));
            assertFalse(adapter.deleteById("malformed"));
        }
    }
}
