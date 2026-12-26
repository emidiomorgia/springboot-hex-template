package com.example.catalog.adapter.out.persistence.jpa.repository;

import com.example.catalog.adapter.out.persistence.jpa.entity.ProductEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

/**
 * Repository tecnico Spring Data, usato solo dall'adapter.
 * Non va confuso con la port {@code ProductRepository} dell'application layer.
 */
public interface ProductJpaRepository extends JpaRepository<ProductEntity, Long>, JpaSpecificationExecutor<ProductEntity> {

    boolean existsBySku(String sku);

    /** @return numero di righe cancellate (0 o 1); {@code deleteById} non dice se il record esisteva */
    long removeById(Long id);
}
