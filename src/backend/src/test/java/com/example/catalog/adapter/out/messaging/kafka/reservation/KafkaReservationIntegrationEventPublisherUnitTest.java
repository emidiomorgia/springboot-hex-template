package com.example.catalog.adapter.out.messaging.kafka.reservation;

import com.example.catalog.adapter.out.messaging.kafka.KafkaEventSender;
import com.example.catalog.adapter.out.messaging.kafka.NoOpTransactionManager;
import com.example.catalog.application.reservation.port.ReservationIntegrationEvent;
import com.example.catalog.application.reservation.port.ReservationIntegrationEvent.Type;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class KafkaReservationIntegrationEventPublisherUnitTest {

    private static final UUID ID = UUID.randomUUID();
    private static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");

    @Mock
    KafkaEventSender sender;

    private final TransactionTemplate transaction = new TransactionTemplate(new NoOpTransactionManager());

    private KafkaReservationIntegrationEventPublisher publisher;

    @BeforeEach
    void setUp() {
        publisher = new KafkaReservationIntegrationEventPublisher(sender, "topic");
    }

    private static ReservationIntegrationEvent event(Type type) {
        return new ReservationIntegrationEvent(type, ID, "SKU-1", "C1", 5, 95, NOW);
    }

    @Test
    void sends_only_after_commit_keyed_by_reservation_id() {
        transaction.executeWithoutResult(status -> {
            publisher.publish(event(Type.CONFIRMED));
            verifyNoInteractions(sender);
        });

        var captor = ArgumentCaptor.forClass(StockReservationMessage.class);
        verify(sender).send(eq("topic"), eq(ID.toString()), captor.capture());
        var payload = captor.getValue();
        assertEquals("StockReservationConfirmed", payload.eventType());
        assertEquals(NOW, payload.occurredAt());
        assertEquals(new StockReservationMessage.Data(ID, "SKU-1", "C1", 5, 95), payload.data());
    }

    @Test
    void does_not_send_on_rollback() {
        transaction.executeWithoutResult(status -> {
            publisher.publish(event(Type.CANCELLED));
            status.setRollbackOnly();
        });

        verifyNoInteractions(sender);
    }

    @Test
    void requires_a_transaction() {
        assertThrows(IllegalStateException.class, () -> publisher.publish(event(Type.CHANGED)));
        verifyNoInteractions(sender);
    }
}
