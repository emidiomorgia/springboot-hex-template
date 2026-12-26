package com.example.catalog.adapter.out.persistence.mongo;

import com.example.catalog.application.pagination.PageRequest;
import com.example.catalog.application.pagination.SortDirection;
import com.example.catalog.application.port.out.SupplierSearchCriteria;
import org.bson.types.ObjectId;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.query.Criteria;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/** Filtro, ordinamento e conversione degli id della ricerca fornitori. */
public final class SupplierQueries {

    /** Whitelist campo logico -> campo del documento. */
    private static final Map<String, String> SORTABLE_FIELDS = Map.of(
            "name", "name",
            "code", "code",
            "createdAt", "createdAt");

    private SupplierQueries() {
    }

    /** Un id che non e' un ObjectId valido non puo' esistere: equivale a "non trovato". */
    public static Optional<ObjectId> toObjectId(String id) {
        return id != null && ObjectId.isValid(id) ? Optional.of(new ObjectId(id)) : Optional.empty();
    }

    /** Condizioni in AND; filtro vuoto se tutti i criteri sono null. */
    public static Criteria where(SupplierSearchCriteria criteria) {
        List<Criteria> conditions = new ArrayList<>();
        if (criteria.name() != null) {
            // Pattern.quote: l'input dell'utente non viene interpretato come regex
            conditions.add(Criteria.where("name").regex(Pattern.quote(criteria.name()), "i"));
        }
        if (criteria.country() != null) {
            conditions.add(Criteria.where("country").is(criteria.country()));
        }
        if (criteria.category() != null) {
            // su un campo array, l'uguaglianza significa "l'array contiene il valore"
            conditions.add(Criteria.where("categories").is(criteria.category()));
        }
        if (criteria.active() != null) {
            conditions.add(Criteria.where("active").is(criteria.active()));
        }
        return conditions.isEmpty() ? new Criteria() : new Criteria().andOperator(conditions);
    }

    public static Sort sort(PageRequest pageRequest) {
        String field = pageRequest.sortBy() == null ? "id" : SORTABLE_FIELDS.getOrDefault(pageRequest.sortBy(), "id");
        Sort.Direction direction = pageRequest.direction() == SortDirection.DESC
                ? Sort.Direction.DESC
                : Sort.Direction.ASC;
        // L'id come secondo criterio rende la paginazione deterministica
        return Sort.by(direction, field).and(Sort.by(Sort.Direction.ASC, "id"));
    }
}
