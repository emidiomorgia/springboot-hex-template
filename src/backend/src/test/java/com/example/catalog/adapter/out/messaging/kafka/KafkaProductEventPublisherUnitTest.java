package com.example.catalog.adapter.out.messaging.kafka;

import com.example.catalog.adapter.out.messaging.kafka.mapper.ProductCreatedMessageMapper;
import com.example.catalog.adapter.out.messaging.kafka.message.ProductCreatedMessage;
import com.example.catalog.domain.model.Product;
import org.apache.kafka.common.KafkaException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Unit test del publisher: KafkaTemplate mock e transazioni Spring senza database, nessun broker. */
@ExtendWith(MockitoExtension.class)
class KafkaProductEventPublisherUnitTest {

    private static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");
    private static final String TOPIC = "topic";

    @Mock
    KafkaTemplate<String, ProductCreatedMessage> kafkaTemplate;

    private final TransactionTemplate transaction = new TransactionTemplate(new NoOpTransactionManager());

    private KafkaProductEventPublisher publisher;

    @BeforeEach
    void setUp() {
        publisher = new KafkaProductEventPublisher(kafkaTemplate,
                Mappers.getMapper(ProductCreatedMessageMapper.class), Clock.fixed(NOW, ZoneOffset.UTC), TOPIC);
    }

    private static Product product() {
        return new Product(1L, "SKU-1", "Mouse", null, "peripherals", BigDecimal.TEN, 1, true, NOW, NOW);
    }

    private void stubSend() {
        when(kafkaTemplate.send(any(), any(), any())).thenReturn(new CompletableFuture<>());
    }

    /** Verifica anche la chiave del record: lo SKU. */
    private ProductCreatedMessage sentPayload() {
        var payload = ArgumentCaptor.forClass(ProductCreatedMessage.class);
        verify(kafkaTemplate).send(eq(TOPIC), eq("SKU-1"), payload.capture());
        return payload.getValue();
    }

    @Test
    void sends_only_after_commit_when_transaction_is_active() {
        stubSend();

        transaction.executeWithoutResult(status -> {
            publisher.publishCreated(product());
            verifyNoInteractions(kafkaTemplate);
        });

        assertEquals("SKU-1", sentPayload().data().sku());
    }

    @Test
    void does_not_send_on_rollback() {
        transaction.executeWithoutResult(status -> {
            publisher.publishCreated(product());
            status.setRollbackOnly();
        });

        verifyNoInteractions(kafkaTemplate);
    }

    @Test
    void sends_immediately_without_transaction() {
        stubSend();

        publisher.publishCreated(product());

        var payload = sentPayload();
        assertEquals(ProductCreatedMessage.EVENT_TYPE, payload.eventType());
        assertEquals(NOW, payload.occurredAt());
        assertNotNull(payload.eventId());
        assertEquals(1L, payload.data().id());
    }

    @Test
    void send_failure_after_commit_does_not_reach_the_caller() {
        when(kafkaTemplate.send(any(), any(), any())).thenThrow(new KafkaException("broker non raggiungibile"));

        assertDoesNotThrow(() -> transaction.executeWithoutResult(status -> publisher.publishCreated(product())));
    }

    /** Gestisce solo le sincronizzazioni (afterCommit, ...), senza alcuna risorsa transazionale. */
    private static class NoOpTransactionManager extends AbstractPlatformTransactionManager {

        @Override
        protected Object doGetTransaction() {
            return new Object();
        }

        @Override
        protected void doBegin(Object transaction, TransactionDefinition definition) {
        }

        @Override
        protected void doCommit(DefaultTransactionStatus status) {
        }

        @Override
        protected void doRollback(DefaultTransactionStatus status) {
        }
    }
}
