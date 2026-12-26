package com.example.catalog.adapter.out.persistence.r2dbc;

import com.example.catalog.PostgresTestConfiguration;
import com.example.catalog.adapter.out.persistence.r2dbc.mapper.ProductRowMapperImpl;
import com.example.catalog.application.port.out.CategoryStatistics;
import com.example.catalog.domain.model.Product;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.data.r2dbc.test.autoconfigure.DataR2dbcTest;
import org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Stessi casi di {@code CategoryStatisticsPersistenceAdapterTest}, con la query SQL eseguita via R2DBC. */
@DataR2dbcTest
@ImportAutoConfiguration(FlywayAutoConfiguration.class)
@Import({PostgresTestConfiguration.class, ReactiveCategoryStatisticsPersistenceAdapter.class,
        ReactiveProductPersistenceAdapter.class, ProductRowMapperImpl.class})
@Tag("database")
class ReactiveCategoryStatisticsPersistenceAdapterTest {

    private static final Instant T0 = Instant.parse("2026-01-01T10:00:00Z");

    @Autowired
    ReactiveCategoryStatisticsPersistenceAdapter adapter;

    @Autowired
    ReactiveProductPersistenceAdapter productAdapter;

    private String category;

    @BeforeEach
    void setUp() {
        category = "RCat-" + UUID.randomUUID().toString().substring(0, 8);
    }

    private void save(String price, int stock, boolean active) {
        String sku = "SKU-" + UUID.randomUUID().toString().substring(0, 8);
        productAdapter.save(new Product(null, sku, "p", null, category, new BigDecimal(price), stock, active, T0, T0))
                .block(Duration.ofSeconds(10));
    }

    private CategoryStatistics statisticsFor(String name) {
        return adapter.statisticsFor(name).block(Duration.ofSeconds(10));
    }

    @Test
    void computes_aggregates_of_the_category() {
        save("10.00", 5, true);
        save("20.00", 7, true);
        save("30.05", 0, false);

        assertEquals(new CategoryStatistics(3, 2, new BigDecimal("20.02"), new BigDecimal("10.00"),
                new BigDecimal("30.05"), 12), statisticsFor(category));
    }

    @Test
    void category_match_is_case_insensitive() {
        save("10.00", 1, true);

        assertEquals(1, statisticsFor(category.toUpperCase(Locale.ROOT)).productCount());
    }

    @Test
    void empty_category_returns_empty_statistics() {
        assertEquals(CategoryStatistics.empty(), statisticsFor(category));
    }
}
