package com.example.catalog.adapter.out.persistence.jpa;

import com.example.catalog.adapter.out.persistence.jpa.entity.ProductEntity;
import com.example.catalog.application.pagination.PageRequest;
import com.example.catalog.application.pagination.SortDirection;
import com.example.catalog.application.port.out.ProductSearchCriteria;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Costruzione di filtro e ordinamento della ricerca prodotti. */
public final class ProductQueries {

    /** Whitelist campo logico -> attributo JPA: un campo sconosciuto non arriva mai all'ORDER BY. */
    private static final Map<String, String> SORTABLE_FIELDS = Map.of(
            "name", "name",
            "price", "price",
            "sku", "sku",
            "createdAt", "createdAt");

    private ProductQueries() {
    }

    /** Condizioni in AND; nessuna condizione se tutti i filtri sono null. */
    public static Specification<ProductEntity> where(ProductSearchCriteria criteria) {
        return (product, query, cb) -> {
            List<Predicate> conditions = new ArrayList<>();
            if (criteria.name() != null) {
                conditions.add(cb.like(cb.lower(product.get("name")),
                        "%" + criteria.name().toLowerCase(Locale.ROOT) + "%"));
            }
            if (criteria.category() != null) {
                conditions.add(cb.equal(cb.lower(product.get("category")),
                        criteria.category().toLowerCase(Locale.ROOT)));
            }
            if (criteria.minPrice() != null) {
                conditions.add(cb.greaterThanOrEqualTo(product.get("price"), criteria.minPrice()));
            }
            if (criteria.maxPrice() != null) {
                conditions.add(cb.lessThanOrEqualTo(product.get("price"), criteria.maxPrice()));
            }
            if (criteria.active() != null) {
                conditions.add(cb.equal(product.get("active"), criteria.active()));
            }
            return cb.and(conditions.toArray(Predicate[]::new));
        };
    }

    public static Sort sort(PageRequest pageRequest) {
        String field = pageRequest.sortBy() == null ? "id" : SORTABLE_FIELDS.getOrDefault(pageRequest.sortBy(), "id");
        Sort.Direction direction = pageRequest.direction() == SortDirection.DESC
                ? Sort.Direction.DESC
                : Sort.Direction.ASC;
        // "id" come secondo criterio rende la paginazione deterministica
        return Sort.by(direction, field).and(Sort.by(Sort.Direction.ASC, "id"));
    }
}
