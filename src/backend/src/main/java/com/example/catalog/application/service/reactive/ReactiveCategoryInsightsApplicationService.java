package com.example.catalog.application.service.reactive;

import com.example.catalog.application.dto.CategoryInsightsResult;
import com.example.catalog.application.exception.InsightsTimeoutException;
import com.example.catalog.application.mapper.CategoryInsightsResultMapper;
import com.example.catalog.application.port.in.reactive.ReactiveCategoryInsightsUseCase;
import com.example.catalog.application.port.out.reactive.ReactiveCategoryStatisticsReader;
import com.example.catalog.application.query.GetCategoryInsightsQuery;
import com.example.catalog.application.simulation.DemandSimulator;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;

import java.time.Duration;
import java.util.concurrent.Executor;

/**
 * Versione reattiva di {@link com.example.catalog.application.service.CategoryInsightsApplicationService}.
 * <pre>
 *            ┌─► ReactiveCategoryStatisticsReader (I/O non bloccante: nessun thread occupato) ─┐
 *  richiesta ┤                                                                                ├─► zip ─► result
 *            └─► subscribeOn(cpuExecutor) : DemandSimulator (CPU bound)                      ─┘
 * </pre>
 * Differenze rispetto alla versione con {@code CompletableFuture}:
 * <ul>
 *   <li>la query non ha bisogno di un executor: il driver reattivo invia la richiesta e libera il thread;</li>
 *   <li>il calcolo, che bloccherebbe l'event loop, viene spostato sul pool CPU con {@code subscribeOn}: solo lui,
 *       non tutto l'endpoint;</li>
 *   <li>niente {@code join()}: nessun thread resta in attesa, la combinazione avviene quando arriva il secondo
 *       risultato. Il timeout e' un operatore della pipeline;</li>
 *   <li>tutto e' lazy: nulla parte finche' WebFlux non si sottoscrive al Mono restituito.</li>
 * </ul>
 * Stesso limite sulla cancellazione: se un ramo fallisce o scade il timeout, Reactor cancella la sottoscrizione
 * all'altro, ma un calcolo gia' in esecuzione sul pool CPU arriva comunque alla fine.
 */
@Service
public class ReactiveCategoryInsightsApplicationService implements ReactiveCategoryInsightsUseCase {

    private final ReactiveCategoryStatisticsReader statisticsReader;
    private final DemandSimulator demandSimulator;
    private final CategoryInsightsResultMapper resultMapper;
    private final Scheduler cpuScheduler;
    private final Duration timeout;

    /** Costruttore esplicito: Lombok non copierebbe i qualificatori {@code @Qualifier} sui parametri. */
    public ReactiveCategoryInsightsApplicationService(ReactiveCategoryStatisticsReader statisticsReader,
                                                      DemandSimulator demandSimulator,
                                                      CategoryInsightsResultMapper resultMapper,
                                                      @Qualifier("cpuExecutor") Executor cpuExecutor,
                                                      @Value("${catalog.insights.timeout}") Duration timeout) {
        this.statisticsReader = statisticsReader;
        this.demandSimulator = demandSimulator;
        this.resultMapper = resultMapper;
        this.cpuScheduler = Schedulers.fromExecutor(cpuExecutor);
        this.timeout = timeout;
    }

    @Override
    public Mono<CategoryInsightsResult> getInsights(GetCategoryInsightsQuery query) {
        String category = query.category();

        // timed(): valore e millisecondi trascorsi dalla sottoscrizione
        var statistics = Mono.defer(() -> statisticsReader.statisticsFor(category)).timed();
        var simulation = Mono.fromCallable(() -> demandSimulator.simulate(category, query.simulations()))
                .subscribeOn(cpuScheduler)
                .timed();

        // zip si sottoscrive a entrambi insieme; il primo fallimento fa fallire il risultato
        return Mono.zip(statistics, simulation)
                .timed()
                .map(both -> {
                    var stats = both.get().getT1();
                    var sim = both.get().getT2();
                    return resultMapper.toResult(category, stats.get(), sim.get(), new CategoryInsightsResult.Timings(
                            stats.elapsed().toMillis(), sim.elapsed().toMillis(), both.elapsed().toMillis()));
                })
                .timeout(timeout, Mono.error(() -> new InsightsTimeoutException(category, timeout)));
    }
}
