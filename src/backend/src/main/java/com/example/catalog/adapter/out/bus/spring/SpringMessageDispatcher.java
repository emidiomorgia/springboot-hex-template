package com.example.catalog.adapter.out.bus.spring;

import com.example.catalog.application.cqs.Message;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Executor;
import java.util.function.Supplier;

/**
 * Consegna dei messaggi con gli eventi Spring ({@code publishEvent} / {@code @EventListener}).
 * <p>
 * Un {@code @EventListener} gira sul thread che pubblica l'evento e le sue eccezioni arrivano a chi pubblica:
 * l'asincronia sta quindi in {@link #async}, che esegue l'intera unita' di lavoro su un thread del pool.
 */
@Component
class SpringMessageDispatcher {

    private final ApplicationEventPublisher events;
    private final Executor executor;

    SpringMessageDispatcher(ApplicationEventPublisher events, @Qualifier("dbExecutor") Executor executor) {
        this.events = events;
        this.executor = executor;
    }

    /** Esegue il lavoro su un altro thread. In caso di errore lo stage termina con l'eccezione originale. */
    <R> CompletionStage<R> async(Supplier<R> work) {
        var result = new CompletableFuture<R>();
        executor.execute(() -> {
            try {
                result.complete(work.get());
            } catch (Throwable failure) {
                result.completeExceptionally(failure);
            }
        });
        return result;
    }

    /** Consegna l'evento agli handler, sul thread corrente. */
    void deliver(Object event) {
        events.publishEvent(event);
    }

    /** Consegna il messaggio al suo handler, sul thread corrente, e ne restituisce la risposta. */
    <R> R send(Message<R> message) {
        deliver(message);
        if (!message.isHandled()) {
            throw new IllegalStateException("No handler for " + message.getClass().getSimpleName());
        }
        return message.response();
    }
}
