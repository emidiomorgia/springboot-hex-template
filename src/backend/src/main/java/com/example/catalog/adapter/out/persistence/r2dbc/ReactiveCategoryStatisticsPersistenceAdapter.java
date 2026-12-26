package com.example.catalog.adapter.out.persistence.r2dbc;

import com.example.catalog.application.port.out.CategoryStatistics;
import com.example.catalog.application.port.out.reactive.ReactiveCategoryStatisticsReader;
import io.r2dbc.spi.Readable;
import lombok.RequiredArgsConstructor;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Mono;

import java.math.BigDecimal;
import java.util.Locale;

/**
 * Driven adapter reattivo delle statistiche di categoria: una sola query SQL aggregata. Nessun thread resta in
 * attesa del database.
 */
@Repository
@RequiredArgsConstructor
public class ReactiveCategoryStatisticsPersistenceAdapter implements ReactiveCategoryStatisticsReader {

    static final String STATISTICS_SQL = """
            select count(*)                       as product_count,
                   count(*) filter (where active) as active_count,
                   round(avg(price), 2)           as average_price,
                   min(price)                     as min_price,
                   max(price)                     as max_price,
                   sum(stock)                     as total_stock
            from product
            where lower(category) = :category""";

    private final DatabaseClient databaseClient;

    @Override
    public Mono<CategoryStatistics> statisticsFor(String category) {
        return databaseClient.sql(STATISTICS_SQL)
                .bind("category", category.toLowerCase(Locale.ROOT))
                .map(ReactiveCategoryStatisticsPersistenceAdapter::toStatistics)
                .one();
    }

    /** Senza prodotti i conteggi sono 0 e gli altri aggregati null. */
    private static CategoryStatistics toStatistics(Readable row) {
        long count = row.get("product_count", Long.class);
        if (count == 0) {
            return CategoryStatistics.empty();
        }
        return new CategoryStatistics(
                count,
                row.get("active_count", Long.class),
                row.get("average_price", BigDecimal.class),
                row.get("min_price", BigDecimal.class),
                row.get("max_price", BigDecimal.class),
                row.get("total_stock", Long.class));
    }
}
