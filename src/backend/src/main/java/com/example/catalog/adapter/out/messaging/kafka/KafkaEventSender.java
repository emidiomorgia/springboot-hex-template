package com.example.catalog.adapter.out.messaging.kafka;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;

/**
 * Invio di un integration event, comune ai publisher. Un errore viene solo registrato nel log: l'invio avviene dopo
 * il commit, quindi propagarlo farebbe credere al client che l'operazione non sia riuscita.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class KafkaEventSender {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    /** @return si completa all'ack del broker, o dopo aver registrato l'errore: non fallisce mai */
    public CompletableFuture<Void> send(String topic, String key, Object payload) {
        return attempt(topic, key, payload).handle((result, failure) -> {
            if (failure != null) {
                log.error("Invio su {} (chiave {}) fallito, evento perso: {}", topic, key, payload, failure);
            }
            return null;
        });
    }

    /** {@code send} puo' fallire anche subito, es. se i metadati del topic non sono disponibili. */
    private CompletableFuture<?> attempt(String topic, String key, Object payload) {
        try {
            return kafkaTemplate.send(topic, key, payload);
        } catch (RuntimeException failure) {
            return CompletableFuture.failedFuture(failure);
        }
    }
}
