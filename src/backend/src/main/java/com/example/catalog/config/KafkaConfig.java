package com.example.catalog.config;

import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.ByteArraySerializer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.kafka.listener.CommonErrorHandler;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.converter.ByteArrayJacksonJsonMessageConverter;
import org.springframework.kafka.support.converter.RecordMessageConverter;
import org.springframework.util.backoff.FixedBackOff;

import java.util.Map;

/** Comportamento comune a tutti i {@code @KafkaListener}: Spring Boot applica questi bean al container dei listener. */
@Configuration(proxyBeanMethods = false)
public class KafkaConfig {

    private static final String DLQ_SUFFIX = ".dlq";

    /** Da byte JSON al tipo del parametro del listener. */
    @Bean
    public RecordMessageConverter recordMessageConverter() {
        return new ByteArrayJacksonJsonMessageConverter();
    }

    /**
     * Ogni errore (JSON malformato, vincoli violati, eccezione dell'handler) sposta subito il messaggio su
     * {@code <topic>.dlq}, senza nuovi tentativi, e il consumo prosegue. Chiave e byte sono quelli originali;
     * Spring aggiunge gli header {@code kafka_dlt-*} con causa e provenienza.
     */
    @Bean
    public CommonErrorHandler kafkaErrorHandler(ProducerFactory<?, ?> producerFactory) {
        var dlqTemplate = new KafkaTemplate<>(producerFactory,
                Map.of(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, ByteArraySerializer.class));
        var recoverer = new DeadLetterPublishingRecoverer(dlqTemplate,
                // Partizione negativa: la sceglie il producer in base alla chiave
                (consumerRecord, exception) -> new TopicPartition(consumerRecord.topic() + DLQ_SUFFIX, -1));
        return new DefaultErrorHandler(recoverer, new FixedBackOff(0, 0));
    }
}
