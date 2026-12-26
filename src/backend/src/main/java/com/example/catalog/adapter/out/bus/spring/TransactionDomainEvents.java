package com.example.catalog.adapter.out.bus.spring;

import com.example.catalog.application.cqs.DomainEventCollector;
import com.example.catalog.domain.shared.AggregateRoot;
import com.example.catalog.domain.shared.DomainEvent;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.ArrayDeque;
import java.util.Optional;
import java.util.Queue;

/**
 * Coda dei domain event della transazione corrente: una per transazione, scartata al suo termine, qualunque sia
 * l'esito. Senza transazione attiva l'uso fallisce.
 */
@Component
class TransactionDomainEvents implements DomainEventCollector {

    @Override
    public void collectFrom(AggregateRoot aggregate) {
        pending().addAll(aggregate.pullDomainEvents());
    }

    Optional<DomainEvent> poll() {
        return Optional.ofNullable(pending().poll());
    }

    @SuppressWarnings("unchecked")
    private Queue<DomainEvent> pending() {
        var bound = (Queue<DomainEvent>) TransactionSynchronizationManager.getResource(this);
        if (bound != null) {
            return bound;
        }
        if (!TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("Domain events require an active transaction");
        }
        var queue = new ArrayDeque<DomainEvent>();
        TransactionSynchronizationManager.bindResource(this, queue);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                // I thread del pool vengono riusati: la coda non deve sopravvivere alla transazione
                TransactionSynchronizationManager.unbindResourceIfPossible(TransactionDomainEvents.this);
            }
        });
        return queue;
    }
}
