package com.example.catalog.application.handler;

import com.example.catalog.application.command.ImportProductCommand;
import com.example.catalog.application.mapper.ProductCommandMapper;
import com.example.catalog.application.port.in.ImportProductUseCase;
import com.example.catalog.application.port.out.ProductEventPublisher;
import com.example.catalog.application.port.out.ProductRepository;
import com.example.catalog.domain.model.Product;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;

/**
 * Handler applicativo dell'integration event "prodotto importato" da un altro microservizio.
 * <p>
 * Flusso: command  ->  Product (mapper)  ->  ProductRepository (port)  ->  ProductEventPublisher (port).
 * Come gli application service dipende solo da port e modello: testabile senza Kafka e senza database.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProductImportedHandler implements ImportProductUseCase {

    private final ProductRepository productRepository;
    private final ProductCommandMapper commandMapper;
    private final ProductEventPublisher eventPublisher;
    private final Clock clock;

    @Override
    @Transactional
    public void handle(ImportProductCommand command) {
        // Kafka consegna almeno una volta: lo stesso evento puo' arrivare piu' volte.
        // Uno SKU gia' presente non e' un errore (niente retry ne' DLQ), il messaggio viene scartato.
        if (productRepository.existsBySku(command.sku())) {
            log.info("Prodotto con SKU {} gia' presente, evento {} ignorato", command.sku(), command.sourceEventId());
            return;
        }
        Product saved = productRepository.save(commandMapper.toNewProduct(command, clock.instant()));
        eventPublisher.publishCreated(saved);
        log.info("Prodotto {} (SKU {}) creato dall'evento {}", saved.getId(), saved.getSku(), command.sourceEventId());
    }
}
