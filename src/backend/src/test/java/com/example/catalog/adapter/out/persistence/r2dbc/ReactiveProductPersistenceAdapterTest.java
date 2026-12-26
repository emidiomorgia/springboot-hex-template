package com.example.catalog.adapter.out.persistence.r2dbc;

import com.example.catalog.PostgresTestConfiguration;
import com.example.catalog.adapter.out.persistence.r2dbc.mapper.ProductRowMapperImpl;
import com.example.catalog.application.pagination.PageRequest;
import com.example.catalog.application.pagination.PageResult;
import com.example.catalog.application.pagination.SortDirection;
import com.example.catalog.application.port.out.ProductSearchCriteria;
import com.example.catalog.domain.exception.ProductNotFoundException;
import com.example.catalog.domain.model.Product;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.data.r2dbc.test.autoconfigure.DataR2dbcTest;
import org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Test dell'adapter R2DBC e delle transazioni reattive contro PostgreSQL reale, con lo schema di Flyway.
 * <p>
 * Niente rollback finale: {@code @Transactional} dei test non vale per R2DBC. L'isolamento viene da categoria e SKU
 * univoci per test, come per MongoDB.
 */
@DataR2dbcTest
@ImportAutoConfiguration(FlywayAutoConfiguration.class)
@Import({PostgresTestConfiguration.class, ReactiveProductPersistenceAdapter.class, R2dbcTransactions.class,
        ProductRowMapperImpl.class})
@Tag("database")
class ReactiveProductPersistenceAdapterTest {

    private static final Instant T0 = Instant.parse("2026-01-01T10:00:00Z");
    private static final Instant T1 = Instant.parse("2026-01-02T10:00:00Z");

    @Autowired
    ReactiveProductPersistenceAdapter adapter;

    @Autowired
    R2dbcTransactions transactions;

    private String category;

    @BeforeEach
    void setUp() {
        category = unique("rcat");
    }

    private static String unique(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8);
    }

    private static <T> T await(Mono<T> mono) {
        return mono.block(Duration.ofSeconds(10));
    }

    private Product newProduct(String sku, String name, String price, boolean active) {
        return new Product(null, sku, name, "desc " + name, category, new BigDecimal(price), 10, active, T0, T0);
    }

    private Product saveNew(String name, String price, boolean active) {
        return await(adapter.save(newProduct(unique("SKU"), name, price, active)));
    }

    private PageResult<Product> searchInCategory(String name, String minPrice, String maxPrice, Boolean active,
                                                 int page, int size, String sortBy, SortDirection direction) {
        var criteria = new ProductSearchCriteria(
                name,
                category.toUpperCase(),
                minPrice == null ? null : new BigDecimal(minPrice),
                maxPrice == null ? null : new BigDecimal(maxPrice),
                active);
        return await(adapter.search(criteria, new PageRequest(page, size, sortBy, direction)));
    }

    private static List<String> names(PageResult<Product> page) {
        return page.content().stream().map(Product::getName).toList();
    }

    // ------------------------------------------------------------ save

    @Test
    void save_insert_assigns_id_and_persists_all_fields() {
        String sku = unique("SKU");
        Product saved = await(adapter.save(newProduct(sku, "Mouse", "19.90", true)));
        assertNotNull(saved.getId());

        Product loaded = await(adapter.findById(saved.getId()));

        assertEquals(sku, loaded.getSku());
        assertEquals("Mouse", loaded.getName());
        assertEquals("desc Mouse", loaded.getDescription());
        assertEquals(category, loaded.getCategory());
        assertEquals(new BigDecimal("19.90"), loaded.getPrice());
        assertEquals(10, loaded.getStock());
        assertTrue(loaded.isActive());
        assertEquals(T0, loaded.getCreatedAt());
        assertEquals(T0, loaded.getUpdatedAt());
    }

    @Test
    void save_update_overwrites_fields_and_keeps_created_at() {
        Product saved = saveNew("Mouse", "19.90", true);

        saved.setName("Mouse Pro");
        saved.setDescription(null);
        saved.setPrice(new BigDecimal("39.90"));
        saved.setActive(false);
        saved.setCreatedAt(T1); // ignorato: created_at non si modifica dopo l'insert
        saved.setUpdatedAt(T1);
        await(adapter.save(saved));

        Product loaded = await(adapter.findById(saved.getId()));

        assertEquals("Mouse Pro", loaded.getName());
        assertNull(loaded.getDescription());
        assertEquals(new BigDecimal("39.90"), loaded.getPrice());
        assertFalse(loaded.isActive());
        assertEquals(T0, loaded.getCreatedAt());
        assertEquals(T1, loaded.getUpdatedAt());
    }

    @Test
    void save_update_of_missing_product_fails() {
        Product ghost = newProduct(unique("SKU"), "Fantasma", "1.00", true);
        ghost.setId(Long.MAX_VALUE);

        var ex = assertThrows(ProductNotFoundException.class, () -> await(adapter.save(ghost)));
        assertEquals(Long.MAX_VALUE, ex.getProductId());
    }

    @Test
    void save_duplicate_sku_violates_unique_constraint() {
        String sku = unique("SKU");
        await(adapter.save(newProduct(sku, "Mouse", "19.90", true)));

        assertThrows(DataIntegrityViolationException.class,
                () -> await(adapter.save(newProduct(sku, "Altro", "5.00", true))));
    }

    // ------------------------------------------------------------ transazioni

    @Test
    void failed_transaction_rolls_back_previous_writes() {
        String sku = unique("SKU");

        transactions.inTransaction(() -> adapter.save(newProduct(sku, "Mouse", "19.90", true))
                        .then(Mono.error(new IllegalStateException("errore dopo la scrittura"))))
                .as(StepVerifier::create)
                .verifyError(IllegalStateException.class);

        assertFalse(await(adapter.existsBySku(sku)));
    }

    @Test
    void result_is_emitted_only_after_commit() {
        String sku = unique("SKU");

        // existsBySku usa un'altra connessione: vede la riga solo se il commit e' gia' avvenuto
        Boolean visible = await(transactions.inTransaction(() -> adapter.save(newProduct(sku, "Mouse", "1.00", true)))
                .flatMap(saved -> adapter.existsBySku(sku)));

        assertTrue(visible);
    }

    @Test
    void uncommitted_writes_are_visible_only_inside_the_transaction() {
        String sku = unique("SKU");

        Boolean outside = await(transactions.inTransaction(() -> adapter.save(newProduct(sku, "Mouse", "1.00", true))
                .then(adapter.existsBySku(sku))
                .doOnNext(inside -> assertTrue(inside))
                // block su un altro thread: nuova sottoscrizione, senza la transazione nel contesto
                .then(Mono.fromCallable(() -> await(adapter.existsBySku(sku)))
                        .subscribeOn(reactor.core.scheduler.Schedulers.boundedElastic()))));

        assertFalse(outside);
    }

    // ------------------------------------------------------------ lookup

    @Test
    void find_missing_returns_empty() {
        assertNull(await(adapter.findById(Long.MAX_VALUE)));
    }

    @Test
    void exists_by_sku_and_delete() {
        Product saved = saveNew("Mouse", "19.90", true);

        assertTrue(await(adapter.existsBySku(saved.getSku())));
        assertTrue(await(adapter.deleteById(saved.getId())));
        assertFalse(await(adapter.existsBySku(saved.getSku())));
        assertFalse(await(adapter.deleteById(saved.getId())));
    }

    // ------------------------------------------------------------ search e stream

    private void seedSearchData() {
        saveNew("Mouse ottico", "15.00", true);
        saveNew("Mouse wireless", "35.00", true);
        saveNew("Monitor 27", "299.00", true);
        saveNew("Mouse vintage", "5.00", false);
    }

    @Test
    void search_category_match_is_case_insensitive() {
        seedSearchData();

        var page = searchInCategory(null, null, null, null, 0, 20, "name", SortDirection.ASC);

        assertEquals(4, page.totalElements());
        assertEquals(List.of("Monitor 27", "Mouse ottico", "Mouse vintage", "Mouse wireless"), names(page));
    }

    @Test
    void search_name_filter_is_case_insensitive_contains() {
        seedSearchData();

        var page = searchInCategory("USE V", null, null, null, 0, 20, "name", SortDirection.ASC);

        assertEquals(List.of("Mouse vintage"), names(page));
    }

    @Test
    void search_price_range_is_inclusive() {
        seedSearchData();

        var page = searchInCategory(null, "15.00", "35.00", null, 0, 20, "price", SortDirection.ASC);

        assertEquals(List.of("Mouse ottico", "Mouse wireless"), names(page));
    }

    @Test
    void search_combined_filters_sorted_by_price_desc() {
        seedSearchData();

        var page = searchInCategory("mouse", "10", "40", true, 0, 20, "price", SortDirection.DESC);

        assertEquals(2, page.totalElements());
        assertEquals(List.of("Mouse wireless", "Mouse ottico"), names(page));
    }

    @Test
    void search_paginates_with_total_count() {
        seedSearchData();

        var second = searchInCategory(null, null, null, null, 1, 3, "price", SortDirection.ASC);

        assertEquals(4, second.totalElements());
        assertEquals(2, second.totalPages());
        assertEquals(List.of("Monitor 27"), names(second));
    }

    @Test
    void search_without_filters_and_with_unknown_sort_field_works() {
        saveNew("Mouse", "1.00", true);

        var page = await(adapter.search(new ProductSearchCriteria(null, null, null, null, null),
                new PageRequest(0, 1, "password", SortDirection.ASC)));

        assertEquals(1, page.content().size());
        assertTrue(page.totalElements() >= 1);
    }

    @Test
    void stream_emits_all_matching_products_in_order() {
        seedSearchData();

        adapter.stream(new ProductSearchCriteria("mouse", category, null, null, null), "price", SortDirection.ASC)
                .map(Product::getName)
                .as(StepVerifier::create)
                .expectNext("Mouse vintage", "Mouse ottico", "Mouse wireless")
                .verifyComplete();
    }
}
