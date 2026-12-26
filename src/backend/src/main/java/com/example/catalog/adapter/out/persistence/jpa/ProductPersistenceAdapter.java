package com.example.catalog.adapter.out.persistence.jpa;

import com.example.catalog.adapter.out.persistence.jpa.entity.ProductEntity;
import com.example.catalog.adapter.out.persistence.jpa.mapper.ProductEntityMapper;
import com.example.catalog.adapter.out.persistence.jpa.repository.ProductJpaRepository;
import com.example.catalog.application.pagination.PageRequest;
import com.example.catalog.application.pagination.PageResult;
import com.example.catalog.application.port.out.ProductRepository;
import com.example.catalog.application.port.out.ProductSearchCriteria;
import com.example.catalog.domain.exception.ProductNotFoundException;
import com.example.catalog.domain.model.Product;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Adapter di uscita (driven adapter): implementa la port {@link ProductRepository}
 * con Spring Data JPA su PostgreSQL.
 * <p>
 * Flusso di risalita: ProductEntity  ->  ProductEntityMapper  ->  Product  ->  application service.
 * Filtro e ordinamento della ricerca sono in {@link ProductQueries}.
 */
@Repository
@RequiredArgsConstructor
public class ProductPersistenceAdapter implements ProductRepository {

    private final ProductJpaRepository jpaRepository;
    private final ProductEntityMapper mapper;

    @Override
    public PageResult<Product> search(ProductSearchCriteria criteria, PageRequest pageRequest) {
        var pageable = org.springframework.data.domain.PageRequest.of(
                pageRequest.page(), pageRequest.size(), ProductQueries.sort(pageRequest));
        var page = jpaRepository.findAll(ProductQueries.where(criteria), pageable);

        List<Product> content = page.getContent().stream()
                .map(mapper::toDomain)
                .toList();
        return new PageResult<>(content, page.getTotalElements(), pageRequest.page(), pageRequest.size());
    }

    @Override
    public Optional<Product> findById(Long id) {
        return jpaRepository.findById(id)
                .map(mapper::toDomain);
    }

    @Override
    public boolean existsBySku(String sku) {
        return jpaRepository.existsBySku(sku);
    }

    @Override
    public Product save(Product product) {
        ProductEntity entity = product.getId() == null
                ? new ProductEntity()
                : jpaRepository.findById(product.getId())
                        .orElseThrow(() -> new ProductNotFoundException(product.getId()));
        mapper.copyToEntity(product, entity);
        // Flush immediato: un vincolo violato emerge qui, prima che il service pubblichi l'evento
        return mapper.toDomain(jpaRepository.saveAndFlush(entity));
    }

    @Override
    public boolean deleteById(Long id) {
        return jpaRepository.removeById(id) > 0;
    }
}
