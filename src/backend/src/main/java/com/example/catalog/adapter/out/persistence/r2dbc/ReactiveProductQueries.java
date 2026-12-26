package com.example.catalog.adapter.out.persistence.r2dbc;

import com.example.catalog.adapter.out.persistence.jpa.ProductQueries;
import com.example.catalog.application.port.out.ProductSearchCriteria;
import org.springframework.data.relational.core.query.Criteria;

import java.util.ArrayList;
import java.util.List;

/** Filtro della ricerca prodotti per R2DBC. L'ordinamento e' lo stesso dello stack bloccante ({@link ProductQueries}). */
final class ReactiveProductQueries {

    private ReactiveProductQueries() {
    }

    /** Condizioni in AND; nessuna condizione se tutti i filtri sono null. */
    static Criteria where(ProductSearchCriteria criteria) {
        List<Criteria> conditions = new ArrayList<>();
        if (criteria.name() != null) {
            conditions.add(Criteria.where("name").like("%" + criteria.name() + "%").ignoreCase(true));
        }
        if (criteria.category() != null) {
            conditions.add(Criteria.where("category").is(criteria.category()).ignoreCase(true));
        }
        if (criteria.minPrice() != null) {
            conditions.add(Criteria.where("price").greaterThanOrEquals(criteria.minPrice()));
        }
        if (criteria.maxPrice() != null) {
            conditions.add(Criteria.where("price").lessThanOrEquals(criteria.maxPrice()));
        }
        if (criteria.active() != null) {
            conditions.add(Criteria.where("active").is(criteria.active()));
        }
        return Criteria.from(conditions);
    }
}
