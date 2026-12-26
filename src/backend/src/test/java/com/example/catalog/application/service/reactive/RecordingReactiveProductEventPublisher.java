package com.example.catalog.application.service.reactive;

import com.example.catalog.application.port.out.reactive.ReactiveProductEventPublisher;
import com.example.catalog.domain.model.Product;
import reactor.core.publisher.Mono;

import java.util.ArrayList;
import java.util.List;

/** Fake del publisher reattivo: registra i prodotti pubblicati e annota "publish" nel registro eventi condiviso. */
public class RecordingReactiveProductEventPublisher implements ReactiveProductEventPublisher {

    private final List<String> events;
    private final List<Product> created = new ArrayList<>();

    public RecordingReactiveProductEventPublisher(List<String> events) {
        this.events = events;
    }

    @Override
    public Mono<Void> publishCreated(Product product) {
        return Mono.fromRunnable(() -> {
            created.add(product);
            events.add("publish:" + product.getSku());
        });
    }

    public List<Product> created() {
        return List.copyOf(created);
    }
}
