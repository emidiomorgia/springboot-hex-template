package com.example.catalog.application.port.out.reactive;

import com.example.catalog.application.port.out.CategoryStatistics;
import reactor.core.publisher.Mono;

/** Versione reattiva di {@link com.example.catalog.application.port.out.CategoryStatisticsReader}. */
public interface ReactiveCategoryStatisticsReader {

    Mono<CategoryStatistics> statisticsFor(String category);
}
