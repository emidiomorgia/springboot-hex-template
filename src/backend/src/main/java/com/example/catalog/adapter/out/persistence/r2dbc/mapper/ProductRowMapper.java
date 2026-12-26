package com.example.catalog.adapter.out.persistence.r2dbc.mapper;

import com.example.catalog.adapter.out.persistence.r2dbc.entity.ProductRow;
import com.example.catalog.domain.model.Product;
import org.mapstruct.AfterMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

/**
 * Traduzione ProductRow &lt;-&gt; Product. Implementazione generata da MapStruct
 * a compile-time e registrata come bean Spring.
 */
@Mapper
public interface ProductRowMapper {

    Product toDomain(ProductRow row);

    /**
     * Copia lo stato del modello sulla riga. L'id e' gestito dal database; createdAt
     * viene valorizzato solo alla prima scrittura (vedi {@link #initCreatedAt}).
     */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    void copyToRow(Product product, @MappingTarget ProductRow row);

    @AfterMapping
    default void initCreatedAt(Product product, @MappingTarget ProductRow row) {
        if (row.getCreatedAt() == null) {
            row.setCreatedAt(product.getCreatedAt());
        }
    }
}
