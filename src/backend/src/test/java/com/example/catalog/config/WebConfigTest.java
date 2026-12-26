package com.example.catalog.config;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.task.SimpleAsyncTaskExecutor;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.reactive.config.EnableWebFlux;
import reactor.core.publisher.Mono;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Su quale thread WebFlux esegue i controller, in base al tipo restituito. Nessun server, nessun container. */
class WebConfigTest {

    private static final String WORKER = "web-worker-";

    private AnnotationConfigApplicationContext context;
    private WebTestClient client;

    @EnableWebFlux
    static class WebFlux {
    }

    /** Ogni endpoint restituisce il nome del thread che esegue il metodo. */
    @RestController
    static class ProbeController {

        @GetMapping("/blocking")
        String blocking() {
            return Thread.currentThread().getName();
        }

        @GetMapping("/mono")
        Mono<String> mono() {
            return Mono.just(Thread.currentThread().getName());
        }

        @GetMapping("/stage")
        CompletionStage<String> stage() {
            return CompletableFuture.completedFuture(Thread.currentThread().getName());
        }
    }

    @BeforeEach
    void setUp() {
        context = new AnnotationConfigApplicationContext();
        context.registerBean(WebConfig.class,
                () -> new WebConfig(new String[] {"http://localhost:5173"}, new SimpleAsyncTaskExecutor(WORKER)));
        context.register(WebFlux.class, ProbeController.class);
        context.refresh();
        client = WebTestClient.bindToApplicationContext(context).build();
    }

    @AfterEach
    void tearDown() {
        context.close();
    }

    private String threadOf(String path) {
        return client.get().uri(path).exchange()
                .expectStatus().isOk()
                .expectBody(String.class).returnResult().getResponseBody();
    }

    @Test
    void blocking_controllers_run_on_the_web_executor() {
        assertTrue(threadOf("/blocking").startsWith(WORKER));
    }

    @Test
    void asynchronous_controllers_stay_on_the_event_loop() {
        assertFalse(threadOf("/mono").startsWith(WORKER));
        assertFalse(threadOf("/stage").startsWith(WORKER));
    }
}
