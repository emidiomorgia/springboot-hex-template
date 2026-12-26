package com.example.catalog.adapter.out.persistence.r2dbc;

import com.example.catalog.adapter.out.persistence.jpa.ProductQueries;
import com.example.catalog.adapter.out.persistence.r2dbc.entity.ProductRow;
import com.example.catalog.adapter.out.persistence.r2dbc.mapper.ProductRowMapper;
import com.example.catalog.application.pagination.PageRequest;
import com.example.catalog.application.pagination.PageResult;
import com.example.catalog.application.pagination.SortDirection;
import com.example.catalog.application.port.out.ProductSearchCriteria;
import com.example.catalog.application.port.out.reactive.ReactiveProductRepository;
import com.example.catalog.domain.exception.ProductNotFoundException;
import com.example.catalog.domain.model.Product;
import lombok.RequiredArgsConstructor;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import static org.springframework.data.relational.core.query.Criteria.where;
import static org.springframework.data.relational.core.query.Query.query;

/**
 * Driven adapter reattivo: implementa {@link ReactiveProductRepository} con Spring Data R2DBC, sulla stessa tabella
 * dell'adapter JPA.
 * <p>
 * Usa {@link R2dbcEntityTemplate} e non un repository Spring Data: i metodi dei repository hanno un
 * {@code @Transactional} che qui userebbe il transaction manager di JPA, bloccante.
 */
@Repository
@RequiredArgsConstructor
public class ReactiveProductPersistenceAdapter implements ReactiveProductRepository {

    private static final int STREAM_FETCH_SIZE = 256;

    private final R2dbcEntityTemplate template;
    private final ProductRowMapper mapper;

    /** Lista e conteggio partono in parallelo, ognuno su una connessione del pool. */
    @Override
    public Mono<PageResult<Product>> search(ProductSearchCriteria criteria, PageRequest pageRequest) {
        var filter = query(ReactiveProductQueries.where(criteria));
        var page = filter.sort(ProductQueries.sort(pageRequest))
                .limit(pageRequest.size())
                .offset((long) pageRequest.page() * pageRequest.size());
        return Mono.zip(
                template.select(page, ProductRow.class).map(mapper::toDomain).collectList(),
                template.count(filter, ProductRow.class),
                (content, total) -> new PageResult<>(content, total, pageRequest.page(), pageRequest.size()));
    }

    /**
     * Le righe vengono lette dal database a blocchi, al ritmo di chi le consuma (backpressure). Senza fetch size
     * PostgreSQL le invierebbe tutte insieme, anche a un client che si e' gia' disconnesso.
     */
    @Override
    public Flux<Product> stream(ProductSearchCriteria criteria, String sortBy, SortDirection direction) {
        var sort = ProductQueries.sort(new PageRequest(0, 1, sortBy, direction));
        return template.select(ProductRow.class)
                .withFetchSize(STREAM_FETCH_SIZE)
                .matching(query(ReactiveProductQueries.where(criteria)).sort(sort))
                .all()
                .map(mapper::toDomain);
    }

    @Override
    public Mono<Product> findById(Long id) {
        return findRow(id).map(mapper::toDomain);
    }

    @Override
    public Mono<Boolean> existsBySku(String sku) {
        return template.exists(query(where("sku").is(sku)), ProductRow.class);
    }

    @Override
    public Mono<Product> save(Product product) {
        return (product.getId() == null ? insert(product) : update(product)).map(mapper::toDomain);
    }

    private Mono<ProductRow> insert(Product product) {
        var row = new ProductRow();
        mapper.copyToRow(product, row);
        return template.insert(row); // l'id generato viene assegnato alla riga
    }

    /** A differenza di JPA non c'e' dirty checking: la riga va riscritta esplicitamente. */
    private Mono<ProductRow> update(Product product) {
        return findRow(product.getId())
                .switchIfEmpty(Mono.error(() -> new ProductNotFoundException(product.getId())))
                .doOnNext(row -> mapper.copyToRow(product, row))
                .flatMap(template::update);
    }

    @Override
    public Mono<Boolean> deleteById(Long id) {
        return template.delete(query(where("id").is(id)), ProductRow.class).map(deleted -> deleted > 0);
    }

    private Mono<ProductRow> findRow(Long id) {
        return template.selectOne(query(where("id").is(id)), ProductRow.class);
    }
}
