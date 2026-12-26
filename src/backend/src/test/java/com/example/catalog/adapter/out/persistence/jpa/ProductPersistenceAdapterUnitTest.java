package com.example.catalog.adapter.out.persistence.jpa;

import com.example.catalog.adapter.out.persistence.jpa.entity.ProductEntity;
import com.example.catalog.adapter.out.persistence.jpa.mapper.ProductEntityMapper;
import com.example.catalog.adapter.out.persistence.jpa.repository.ProductJpaRepository;
import com.example.catalog.application.pagination.PageRequest;
import com.example.catalog.application.pagination.PageResult;
import com.example.catalog.application.pagination.SortDirection;
import com.example.catalog.application.port.out.ProductSearchCriteria;
import com.example.catalog.domain.exception.ProductNotFoundException;
import com.example.catalog.domain.model.Product;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit test del driven adapter di persistenza: nessuno Spring, nessun database.
 * <p>
 * Il repository Spring Data e' un mock Mockito; il mapper e' quello reale generato da MapStruct.
 * Si verifica la logica propria dell'adapter: paginazione e ordinamento richiesti, scelta insert/update,
 * mappatura entity &lt;-&gt; modello. I filtri si verificano in {@link ProductPersistenceAdapterTest},
 * contro PostgreSQL reale.
 */
@ExtendWith(MockitoExtension.class)
class ProductPersistenceAdapterUnitTest {

    private static final Instant T0 = Instant.parse("2026-01-01T10:00:00Z");
    private static final Instant T1 = Instant.parse("2026-01-02T10:00:00Z");

    @Mock
    ProductJpaRepository jpaRepository;

    private ProductPersistenceAdapter adapter;

    @BeforeEach
    void setUp() {
        adapter = new ProductPersistenceAdapter(jpaRepository, Mappers.getMapper(ProductEntityMapper.class));
    }

    private static ProductEntity entity(Long id, String sku, String name) {
        var e = new ProductEntity();
        e.setId(id);
        e.setSku(sku);
        e.setName(name);
        e.setDescription("desc " + name);
        e.setCategory("peripherals");
        e.setPrice(new BigDecimal("19.90"));
        e.setStock(7);
        e.setActive(true);
        e.setCreatedAt(T0);
        e.setUpdatedAt(T0);
        return e;
    }

    private static Product product(Long id, Instant createdAt, Instant updatedAt) {
        return new Product(id, "SKU-1", "Mouse", "d", "peripherals",
                new BigDecimal("29.90"), 3, false, createdAt, updatedAt);
    }

    @Test
    void search_applies_page_and_sort_and_maps_rows_with_total() {
        var rows = List.of(entity(1L, "A-1", "Mouse"), entity(2L, "A-2", "Tastiera"));
        when(jpaRepository.findAll(ArgumentMatchers.<Specification<ProductEntity>>any(), any(Pageable.class)))
                .thenAnswer(inv -> new PageImpl<>(rows, inv.getArgument(1), 42));

        PageResult<Product> page = adapter.search(new ProductSearchCriteria(null, null, null, null, null),
                new PageRequest(2, 10, "price", SortDirection.DESC));

        var pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(jpaRepository).findAll(ArgumentMatchers.<Specification<ProductEntity>>any(), pageable.capture());
        assertEquals(2, pageable.getValue().getPageNumber());
        assertEquals(10, pageable.getValue().getPageSize());
        assertEquals(Sort.by(Sort.Order.desc("price"), Sort.Order.asc("id")), pageable.getValue().getSort());

        assertEquals(42, page.totalElements());
        assertEquals(5, page.totalPages());
        assertEquals(2, page.page());
        assertEquals(List.of("A-1", "A-2"), page.content().stream().map(Product::getSku).toList());
        assertEquals(T0, page.content().get(0).getCreatedAt());
    }

    @Nested
    @DisplayName("save")
    class Save {

        private ArgumentCaptor<ProductEntity> saved() {
            var captor = ArgumentCaptor.forClass(ProductEntity.class);
            verify(jpaRepository).saveAndFlush(captor.capture());
            return captor;
        }

        @Test
        void insert_persists_new_entity_and_returns_generated_id() {
            when(jpaRepository.saveAndFlush(any(ProductEntity.class))).thenAnswer(inv -> {
                ProductEntity e = inv.getArgument(0);
                e.setId(10L); // simula l'IDENTITY del DB
                return e;
            });

            Product result = adapter.save(product(null, T0, T0));

            verify(jpaRepository, never()).findById(any());
            ProductEntity persisted = saved().getValue();
            assertEquals("SKU-1", persisted.getSku());
            assertEquals(new BigDecimal("29.90"), persisted.getPrice());
            assertFalse(persisted.isActive());
            assertEquals(T0, persisted.getCreatedAt());

            assertEquals(10L, result.getId());
            assertEquals("Mouse", result.getName());
        }

        @Test
        void update_copies_state_on_managed_entity_and_keeps_created_at() {
            ProductEntity managed = entity(3L, "OLD", "Vecchio");
            when(jpaRepository.findById(3L)).thenReturn(Optional.of(managed));
            when(jpaRepository.saveAndFlush(managed)).thenReturn(managed);

            Product result = adapter.save(product(3L, T1, T1));

            assertSame(managed, saved().getValue());
            assertEquals(3L, managed.getId());
            assertEquals("SKU-1", managed.getSku());
            assertEquals("Mouse", managed.getName());
            assertEquals(3, managed.getStock());
            assertEquals(T0, managed.getCreatedAt());
            assertEquals(T1, managed.getUpdatedAt());
            assertEquals(T0, result.getCreatedAt());
        }

        @Test
        void update_of_missing_entity_throws_and_does_not_save() {
            when(jpaRepository.findById(99L)).thenReturn(Optional.empty());

            var ex = assertThrows(ProductNotFoundException.class, () -> adapter.save(product(99L, T0, T0)));

            assertEquals(99L, ex.getProductId());
            verify(jpaRepository, never()).saveAndFlush(any());
        }
    }

    @Nested
    @DisplayName("findById / existsBySku / deleteById")
    class Lookup {

        @Test
        void find_by_id_maps_entity() {
            when(jpaRepository.findById(1L)).thenReturn(Optional.of(entity(1L, "A-1", "Mouse")));

            Product product = adapter.findById(1L).orElseThrow();

            assertEquals(1L, product.getId());
            assertEquals("A-1", product.getSku());
            assertEquals("desc Mouse", product.getDescription());
        }

        @Test
        void find_by_id_missing_returns_empty() {
            when(jpaRepository.findById(1L)).thenReturn(Optional.empty());

            assertTrue(adapter.findById(1L).isEmpty());
        }

        @Test
        void exists_by_sku_delegates_result() {
            when(jpaRepository.existsBySku("A-1")).thenReturn(true);
            when(jpaRepository.existsBySku("NOPE")).thenReturn(false);

            assertTrue(adapter.existsBySku("A-1"));
            assertFalse(adapter.existsBySku("NOPE"));
        }

        @Test
        void delete_by_id_tells_whether_a_row_was_removed() {
            when(jpaRepository.removeById(1L)).thenReturn(1L);
            when(jpaRepository.removeById(2L)).thenReturn(0L);

            assertTrue(adapter.deleteById(1L));
            assertFalse(adapter.deleteById(2L));
        }

        @Test
        void entity_without_description_maps_to_null() {
            ProductEntity e = entity(1L, "A-1", "Mouse");
            e.setDescription(null);
            when(jpaRepository.findById(1L)).thenReturn(Optional.of(e));

            assertNull(adapter.findById(1L).orElseThrow().getDescription());
        }
    }
}
