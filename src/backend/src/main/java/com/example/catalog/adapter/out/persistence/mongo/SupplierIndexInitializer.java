package com.example.catalog.adapter.out.persistence.mongo;

import com.example.catalog.adapter.out.persistence.mongo.document.SupplierDocument;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort.Direction;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.stereotype.Component;

/**
 * Equivalente MongoDB della migrazione Flyway: MongoDB non ha uno schema, ma gli indici vanno creati.
 * createIndex e' idempotente, quindi si esegue a ogni avvio, prima che il server accetti richieste.
 */
@Component
@RequiredArgsConstructor
public class SupplierIndexInitializer {

    private final MongoTemplate mongoTemplate;

    @PostConstruct
    void createIndexes() {
        var indexes = mongoTemplate.indexOps(SupplierDocument.class);
        indexes.createIndex(new Index("code", Direction.ASC).unique().named("uk_supplier_code"));
        indexes.createIndex(new Index("country", Direction.ASC).named("idx_supplier_country"));
        indexes.createIndex(new Index("categories", Direction.ASC).named("idx_supplier_categories"));
    }
}
