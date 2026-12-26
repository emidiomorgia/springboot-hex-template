package com.example.catalog.application.port.in.reactive;

import com.example.catalog.application.dto.CategoryInsightsResult;
import com.example.catalog.application.query.GetCategoryInsightsQuery;
import reactor.core.publisher.Mono;

/** Versione reattiva di {@link com.example.catalog.application.port.in.CategoryInsightsUseCase}. */
public interface ReactiveCategoryInsightsUseCase {

    Mono<CategoryInsightsResult> getInsights(GetCategoryInsightsQuery query);
}
