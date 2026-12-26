package com.example.catalog.adapter.out.bus.spring;

import com.example.catalog.application.cqs.Query;
import com.example.catalog.application.cqs.QueryBus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletionStage;

/** Query bus in memoria sugli eventi Spring. Nessuna transazione: le query non scrivono. */
@Component
@RequiredArgsConstructor
class SpringQueryBus implements QueryBus {

    private final SpringMessageDispatcher dispatcher;

    @Override
    public <R> CompletionStage<R> dispatch(Query<R> query) {
        return dispatcher.async(() -> dispatcher.send(query));
    }
}
