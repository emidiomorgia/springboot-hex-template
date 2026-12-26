package com.example.catalog.adapter.out.bus.spring;

import com.example.catalog.application.cqs.Command;
import com.example.catalog.application.cqs.CommandBus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.concurrent.CompletionStage;

/**
 * Command bus in memoria sugli eventi Spring, con una sola transazione per command.
 * <p>
 * In Spring una transazione e' legata al thread che l'ha aperta e non si propaga ad altri. Per questo il bus sposta
 * su un thread del pool tutta l'unita' di lavoro: apertura della transazione, handler del command, handler dei
 * domain event e commit. Il chiamante non resta bloccato e riceve l'esito dallo stage.
 */
@Component
class SpringCommandBus implements CommandBus {

    private final SpringMessageDispatcher dispatcher;
    private final TransactionDomainEvents domainEvents;
    private final TransactionTemplate transaction;

    SpringCommandBus(SpringMessageDispatcher dispatcher, TransactionDomainEvents domainEvents,
                     PlatformTransactionManager transactionManager) {
        this.dispatcher = dispatcher;
        this.domainEvents = domainEvents;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    @Override
    public <R> CompletionStage<R> dispatch(Command<R> command) {
        return dispatcher.async(() -> transaction.execute(status -> {
            R response = dispatcher.send(command);
            // Anche gli eventi che gli handler aggiungono salvando altri aggregati
            for (var event = domainEvents.poll(); event.isPresent(); event = domainEvents.poll()) {
                dispatcher.deliver(event.get());
            }
            return response;
        }));
    }
}
