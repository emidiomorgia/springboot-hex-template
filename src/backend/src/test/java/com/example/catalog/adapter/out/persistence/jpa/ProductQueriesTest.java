package com.example.catalog.adapter.out.persistence.jpa;

import com.example.catalog.application.pagination.PageRequest;
import com.example.catalog.application.pagination.SortDirection;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Sort;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Ordinamento della ricerca. I filtri sono verificati su PostgreSQL in {@link ProductPersistenceAdapterTest}. */
class ProductQueriesTest {

    @Test
    void sort_uses_whitelist_and_id_as_tiebreaker() {
        Sort sort = ProductQueries.sort(new PageRequest(0, 10, "price", SortDirection.DESC));

        assertEquals(Sort.by(Sort.Order.desc("price"), Sort.Order.asc("id")), sort);
    }

    @Test
    void missing_sort_field_falls_back_to_id() {
        Sort sort = ProductQueries.sort(new PageRequest(0, 10, null, SortDirection.ASC));

        assertEquals("id", sort.iterator().next().getProperty());
    }

    @Test
    void unknown_sort_field_falls_back_to_id() {
        Sort sort = ProductQueries.sort(new PageRequest(0, 10, "drop table", SortDirection.ASC));

        assertEquals("id", sort.iterator().next().getProperty());
    }
}
