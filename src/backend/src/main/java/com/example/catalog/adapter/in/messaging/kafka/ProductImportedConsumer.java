package com.example.catalog.adapter.in.messaging.kafka;

import com.example.catalog.adapter.in.messaging.kafka.mapper.ProductMessageMapper;
import com.example.catalog.adapter.in.messaging.kafka.message.ProductImportedMessage;
import com.example.catalog.application.port.in.ImportProductUseCase;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

/**
 * Driving adapter Kafka: e' il corrispettivo di {@code ProductController} per i messaggi.
 * <p>
 * Valida il messaggio, lo traduce in command e chiama la port di ingresso. Nessuna logica applicativa qui.
 * Un'eccezione sposta il messaggio sul topic DLQ e il consumo prosegue (vedi {@code KafkaConfig}).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ProductImportedConsumer {

    private final ImportProductUseCase importProductUseCase;
    private final ProductMessageMapper mapper;
    private final Validator validator;

    @KafkaListener(topics = "${catalog.kafka.topics.product-imported}")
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
        importProductUseCase.handle(mapper.toCommand(message));
    }
}
