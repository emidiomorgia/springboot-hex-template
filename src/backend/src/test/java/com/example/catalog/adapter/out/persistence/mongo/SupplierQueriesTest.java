package com.example.catalog.adapter.out.persistence.mongo;

import com.example.catalog.application.pagination.PageRequest;
import com.example.catalog.application.pagination.SortDirection;
import com.example.catalog.application.port.out.SupplierSearchCriteria;
import com.mongodb.MongoClientSettings;
import org.bson.BsonDocument;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Sort;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Filtro, ordinamento e conversione degli id. */
class SupplierQueriesTest {

    private static BsonDocument filter(SupplierSearchCriteria criteria) {
        return SupplierQueries.where(criteria).getCriteriaObject()
                .toBsonDocument(BsonDocument.class, MongoClientSettings.getDefaultCodecRegistry());
    }

    @Test
    void empty_criteria_gives_empty_filter() {
        assertEquals(new BsonDocument(), filter(new SupplierSearchCriteria(null, null, null, null)));
    }

    @Test
    void all_criteria_in_and_with_quoted_regex() {
        assertEquals(BsonDocument.parse("""
                {$and: [
                  {name: {$regex: "\\\\Qperi.*\\\\E", $options: "i"}},
                  {country: "IT"},
                  {categories: "audio"},
                  {active: true}
                ]}"""), filter(new SupplierSearchCriteria("peri.*", "IT", "audio", true)));
    }

    @Test
    void sort_uses_whitelist_and_id_as_tiebreaker() {
        assertEquals(Sort.by(Sort.Order.desc("code"), Sort.Order.asc("id")),
                SupplierQueries.sort(new PageRequest(0, 1, "code", SortDirection.DESC)));
        assertEquals("id",
                SupplierQueries.sort(new PageRequest(0, 1, "$where", SortDirection.ASC)).iterator().next().getProperty());
    }

    @Test
    void invalid_object_id_is_empty() {
        assertTrue(SupplierQueries.toObjectId("nope").isEmpty());
        assertTrue(SupplierQueries.toObjectId(null).isEmpty());
        assertTrue(SupplierQueries.toObjectId("665f1c2e8a1b2c3d4e5f6789").isPresent());
    }
}
