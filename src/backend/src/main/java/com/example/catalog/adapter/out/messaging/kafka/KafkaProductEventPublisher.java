package com.example.catalog.adapter.out.messaging.kafka;

import com.example.catalog.adapter.out.messaging.kafka.mapper.ProductCreatedMessageMapper;
import com.example.catalog.adapter.out.messaging.kafka.message.ProductCreatedMessage;
import com.example.catalog.application.port.out.ProductEventPublisher;
import com.example.catalog.domain.model.Product;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Clock;
import java.util.UUID;

/**
 * Driven adapter Kafka: implementa {@link ProductEventPublisher}.
 * <p>
 * Invio diretto dopo il commit: se c'e' una transazione attiva il messaggio parte solo in {@code afterCommit};
 * un rollback (es. SKU duplicato a livello di vincolo) non emette nulla. Senza transazione il messaggio parte subito.
 * <p>
 * Limite noto (niente outbox): se il broker non e' raggiungibile dopo il commit l'evento si perde
 * e resta solo il log dell'errore. Per una garanzia at-least-once serve il transactional outbox.
 */
@Slf4j
@Component
public class KafkaProductEventPublisher implements ProductEventPublisher {

    private final KafkaTemplate<String, ProductCreatedMessage> kafkaTemplate;
    private final ProductCreatedMessageMapper mapper;
    private final Clock clock;
    private final String topic;

    public KafkaProductEventPublisher(KafkaTemplate<String, ProductCreatedMessage> kafkaTemplate,
                                      ProductCreatedMessageMapper mapper,
                                      Clock clock,
                                      @Value("${catalog.kafka.topics.product-created}") String topic) {
        this.kafkaTemplate = kafkaTemplate;
        this.mapper = mapper;
        this.clock = clock;
        this.topic = topic;
    }

    @Override
    public void publishCreated(Product product) {
        // Il messaggio si costruisce subito: dopo il commit il Product potrebbe essere gia' cambiato.
        ProductCreatedMessage payload = mapper.toMessage(product, UUID.randomUUID(), clock.instant());

        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    send(payload);
                }
            });
        } else {
            send(payload);
        }
    }

    private void send(ProductCreatedMessage payload) {
        try {
            // Chiave = SKU: tutti gli eventi dello stesso prodotto finiscono nella stessa partizione (ordinati).
            kafkaTemplate.send(topic, payload.data().sku(), payload)
                    .whenComplete((result, failure) -> {
                        if (failure != null) {
                            logLost(payload, failure);
                        }
                    });
        } catch (RuntimeException failure) {
            // send puo' fallire anche subito (es. metadati non disponibili). Il commit e' gia' avvenuto:
            // propagare l'errore farebbe credere al client che il prodotto non sia stato creato.
            logLost(payload, failure);
        }
    }

    private static void logLost(ProductCreatedMessage payload, Throwable failure) {
        log.error("Invio di {} {} (SKU {}) fallito: evento perso",
                payload.eventType(), payload.eventId(), payload.data().sku(), failure);
    }
}
