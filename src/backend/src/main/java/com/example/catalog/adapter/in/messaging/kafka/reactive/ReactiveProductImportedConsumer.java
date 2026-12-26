package com.example.catalog.adapter.in.messaging.kafka.reactive;

import com.example.catalog.adapter.in.messaging.kafka.mapper.ProductMessageMapper;
import com.example.catalog.adapter.in.messaging.kafka.message.ProductImportedMessage;
import com.example.catalog.application.port.in.reactive.ReactiveImportProductUseCase;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

/**
 * Versione reattiva di {@link com.example.catalog.adapter.in.messaging.kafka.ProductImportedConsumer}: stesse regole,
 * topic e consumer group dedicati.
 * <p>
 * Il {@code block()} e' voluto. Il thread e' quello del container Kafka, non l'event loop, e attendere la fine di un
 * messaggio prima di passare al successivo mantiene l'ordine della partizione. Spring Kafka accetta anche un listener
 * che restituisce {@code Mono}, ma non attende il risultato: due eventi con lo stesso SKU verrebbero elaborati insieme.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReactiveProductImportedConsumer {

    private final ReactiveImportProductUseCase importProductUseCase;
    private final ProductMessageMapper mapper;
    private final Validator validator;

    @KafkaListener(topics = "${catalog.kafka.topics.product-imported-reactive}",
            groupId = "${spring.application.name}-reactive")
    public void consume(@Payload(required = false) ProductImportedMessage message) {
        if (message == null) {
            throw new IllegalArgumentException("Messaggio vuoto");
        }
        var violations = validator.validate(message);
        if (!violations.isEmpty()) {
            throw new ConstraintViolationException("Messaggio " + message.eventId() + " non valido", violations);
        }
        if (!ProductImportedMessage.EVENT_TYPE.equals(message.eventType())) {
            // Tipo non gestito (es. nuova versione del produttore): si ignora senza mandarlo in DLQ.
            log.warn("Evento {} di tipo {} ignorato", message.eventId(), message.eventType());
            return;
        }
        importProductUseCase.handle(mapper.toCommand(message)).block();
    }
}
