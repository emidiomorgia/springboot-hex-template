package com.example.catalog.adapter.out.messaging.kafka.reactive;

import com.example.catalog.adapter.out.messaging.kafka.KafkaEventSender;
import com.example.catalog.adapter.out.messaging.kafka.mapper.ProductCreatedMessageMapper;
import com.example.catalog.adapter.out.messaging.kafka.message.ProductCreatedMessage;
import com.example.catalog.application.port.out.reactive.ReactiveProductEventPublisher;
import com.example.catalog.domain.model.Product;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.Clock;
import java.util.UUID;

/**
 * Versione reattiva di {@link com.example.catalog.adapter.out.messaging.kafka.KafkaProductEventPublisher}.
 * <p>
 * Niente {@code TransactionSynchronization}: il service chiama questa port dopo il Mono della transazione, quindi a
 * commit avvenuto. Il Mono si completa all'ack del broker, quindi la risposta HTTP attende la conferma di Kafka.
 * Un invio fallito viene solo registrato nel log (stesso limite dello stack bloccante, senza outbox).
 */
@Component
public class ReactiveKafkaProductEventPublisher implements ReactiveProductEventPublisher {

    private final KafkaEventSender sender;
    private final ProductCreatedMessageMapper mapper;
    private final Clock clock;
    private final String topic;

    public ReactiveKafkaProductEventPublisher(
            KafkaEventSender sender, ProductCreatedMessageMapper mapper, Clock clock,
            @Value("${catalog.kafka.topics.product-created-reactive}") String topic) {
        this.sender = sender;
        this.mapper = mapper;
        this.clock = clock;
        this.topic = topic;
    }

    @Override
    public Mono<Void> publishCreated(Product product) {
        return Mono.fromFuture(() -> {
                    ProductCreatedMessage payload = mapper.toMessage(product, UUID.randomUUID(), clock.instant());
                    return sender.send(topic, payload.data().sku(), payload);
                }, true) // se il client si disconnette, l'invio gia' partito continua
                // send() del client Kafka puo' bloccare fino a max.block.ms in attesa dei metadati: non sull'event loop
                .subscribeOn(Schedulers.boundedElastic())
                // l'ack arriva sul thread di rete del producer, che va liberato subito
                .publishOn(Schedulers.parallel());
    }
}
