package com.example.catalog.adapter.out.messaging.kafka.reactive;

import com.example.catalog.adapter.out.messaging.kafka.KafkaEventSender;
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
import org.springframework.kafka.support.SendResult;
import reactor.test.StepVerifier;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Unit test del publisher reattivo: KafkaTemplate mock, nessun broker. */
@ExtendWith(MockitoExtension.class)
class ReactiveKafkaProductEventPublisherUnitTest {

    private static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");
    private static final String TOPIC = "topic";
    private static final Duration TIMEOUT = Duration.ofSeconds(5);

    @Mock
    KafkaTemplate<String, Object> kafkaTemplate;

    private ReactiveKafkaProductEventPublisher publisher;

    @BeforeEach
    void setUp() {
        publisher = new ReactiveKafkaProductEventPublisher(new KafkaEventSender(kafkaTemplate),
                Mappers.getMapper(ProductCreatedMessageMapper.class), Clock.fixed(NOW, ZoneOffset.UTC), TOPIC);
    }

    private static Product product() {
        return new Product(1L, "SKU-1", "Mouse", null, "peripherals", BigDecimal.TEN, 1, true, NOW, NOW);
    }

    @Test
    void sends_message_keyed_by_sku_and_completes_on_ack() {
        var ack = new CompletableFuture<SendResult<String, Object>>();
        when(kafkaTemplate.send(any(), any(), any())).thenReturn(ack);

        StepVerifier.create(publisher.publishCreated(product()))
                .expectSubscription()
                .expectNoEvent(Duration.ofMillis(200)) // il broker non ha ancora risposto
                .then(() -> ack.complete(null))
                .expectComplete()
                .verify(TIMEOUT);

        var payload = ArgumentCaptor.forClass(ProductCreatedMessage.class);
        verify(kafkaTemplate).send(eq(TOPIC), eq("SKU-1"), payload.capture());
        assertEquals(ProductCreatedMessage.EVENT_TYPE, payload.getValue().eventType());
        assertEquals(NOW, payload.getValue().occurredAt());
        assertEquals(1L, payload.getValue().data().id());
    }

    @Test
    void is_lazy_until_subscription() {
        publisher.publishCreated(product());

        verifyNoInteractions(kafkaTemplate);
    }

    @Test
    void missing_ack_is_logged_and_recovered() {
        when(kafkaTemplate.send(any(), any(), any()))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("broker down")));

        StepVerifier.create(publisher.publishCreated(product())).expectComplete().verify(TIMEOUT);
    }

    @Test
    void immediate_send_failure_is_logged_and_recovered() {
        when(kafkaTemplate.send(any(), any(), any())).thenThrow(new KafkaException("metadati non disponibili"));

        StepVerifier.create(publisher.publishCreated(product())).expectComplete().verify(TIMEOUT);
    }
}
