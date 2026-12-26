package com.example.catalog.adapter.out.messaging.kafka;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

/**
 * Invio di un integration event, comune ai publisher. Un errore viene solo registrato nel log: l'invio avviene dopo
 * il commit, quindi propagarlo farebbe credere al client che l'operazione non sia riuscita.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class KafkaEventSender {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    public void send(String topic, String key, Object payload) {
        try {
            kafkaTemplate.send(topic, key, payload)
                    .whenComplete((result, failure) -> {
                        if (failure != null) {
                            logLost(topic, key, payload, failure);
                        }
                    });
        } catch (RuntimeException failure) {
            // send puo' fallire anche subito, es. se i metadati del topic non sono disponibili
            logLost(topic, key, payload, failure);
        }
    }

    private static void logLost(String topic, String key, Object payload, Throwable failure) {
        log.error("Invio su {} (chiave {}) fallito, evento perso: {}", topic, key, payload, failure);
    }
}
