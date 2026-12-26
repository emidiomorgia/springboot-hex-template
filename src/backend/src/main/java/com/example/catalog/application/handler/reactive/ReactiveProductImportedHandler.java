package com.example.catalog.application.handler.reactive;

import com.example.catalog.application.command.ImportProductCommand;
import com.example.catalog.application.mapper.ProductCommandMapper;
import com.example.catalog.application.port.in.reactive.ReactiveImportProductUseCase;
import com.example.catalog.application.port.out.reactive.ReactiveProductEventPublisher;
import com.example.catalog.application.port.out.reactive.ReactiveProductRepository;
import com.example.catalog.application.port.out.reactive.ReactiveTransactions;
import com.example.catalog.domain.model.Product;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.time.Clock;

/**
 * Versione reattiva di {@link com.example.catalog.application.handler.ProductImportedHandler}:
 * idempotente sullo SKU, salvataggio in transazione, pubblicazione dopo il commit.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReactiveProductImportedHandler implements ReactiveImportProductUseCase {

    private final ReactiveProductRepository productRepository;
    private final ReactiveTransactions transactions;
    private final ProductCommandMapper commandMapper;
    private final ReactiveProductEventPublisher eventPublisher;
    private final Clock clock;

    @Override
    public Mono<Void> handle(ImportProductCommand command) {
        return transactions.inTransaction(() -> productRepository.existsBySku(command.sku())
                        .flatMap(exists -> exists
                                ? Mono.<Product>empty() // gia' presente: niente da salvare
                                : productRepository.save(commandMapper.toNewProduct(command, clock.instant()))))
                // fuori dalla transazione: si arriva qui solo dopo il commit
                .delayUntil(eventPublisher::publishCreated)
                .doOnNext(saved -> log.info("Prodotto {} (SKU {}) creato dall'evento {}",
                        saved.getId(), saved.getSku(), command.sourceEventId()))
                .switchIfEmpty(Mono.fromRunnable(() -> log.info("Prodotto con SKU {} gia' presente, evento {} ignorato",
                        command.sku(), command.sourceEventId())))
                .then();
    }
}
