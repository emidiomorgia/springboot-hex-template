package com.example.catalog.adapter.out.messaging.kafka.reservation;

import com.example.catalog.adapter.out.messaging.kafka.KafkaEventSender;
import com.example.catalog.application.reservation.port.ReservationIntegrationEvent;
import com.example.catalog.application.reservation.port.ReservationIntegrationEventPublisher;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.UUID;

/**
 * Driven adapter Kafka: invia l'integration event solo dopo il commit della transazione che ha aggiornato i due
 * aggregati. Fuori da una transazione rifiuta l'evento: non ci sarebbe un esito da comunicare.
 * <p>
 * Limite noto (niente outbox): se il broker non e' raggiungibile dopo il commit l'evento si perde e resta solo
 * il log dell'errore. Per una garanzia at-least-once serve il transactional outbox.
 */
@Component
public class KafkaReservationIntegrationEventPublisher implements ReservationIntegrationEventPublisher {

    private final KafkaEventSender sender;
    private final String topic;

    public KafkaReservationIntegrationEventPublisher(
            KafkaEventSender sender, @Value("${catalog.kafka.topics.stock-reservation}") String topic) {
        this.sender = sender;
        this.topic = topic;
    }

    @Override
    public void publish(ReservationIntegrationEvent event) {
        if (!TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("Integration events require an active transaction");
        }
        var payload = toMessage(event);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                // Chiave = id prenotazione: gli eventi della stessa prenotazione restano ordinati nella stessa partizione.
                sender.send(topic, payload.data().reservationId().toString(), payload);
            }
        });
    }

    private static StockReservationMessage toMessage(ReservationIntegrationEvent event) {
        String eventType = switch (event.type()) {
            case CONFIRMED -> "StockReservationConfirmed";
            case CHANGED -> "StockReservationChanged";
            case CANCELLED -> "StockReservationCancelled";
        };
        return new StockReservationMessage(UUID.randomUUID(), eventType, event.occurredAt(),
                new StockReservationMessage.Data(event.reservationId(), event.sku(), event.customerCode(),
                        event.quantity(), event.available()));
    }
}
