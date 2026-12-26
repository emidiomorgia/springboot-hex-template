package com.example.catalog.adapter.out.persistence.r2dbc.entity;

import lombok.Getter;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Riga della tabella {@code product} per Spring Data R2DBC, che non legge le annotazioni JPA di {@code ProductEntity}.
 * Le proprieta' in camelCase corrispondono alle colonne in snake_case.
 */
@Getter
@Setter
@Table("product")
public class ProductRow {

    @Id
    private Long id;
    private String sku;
    private String name;
    private String description;
    private String category;
    private BigDecimal price;
    private int stock;
    private boolean active;
    private Instant createdAt;
    private Instant updatedAt;
}
