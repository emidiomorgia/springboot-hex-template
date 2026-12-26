package com.example.catalog.adapter.out.bus.spring;

import com.example.catalog.adapter.out.messaging.kafka.NoOpTransactionManager;
import com.example.catalog.application.cqs.Command;
import com.example.catalog.application.cqs.CommandBus;
import com.example.catalog.application.cqs.DomainEventCollector;
import com.example.catalog.domain.shared.AggregateRoot;
import com.example.catalog.domain.shared.DomainEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.context.event.EventListener;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Garanzie del bus: handler su un thread diverso dal chiamante, una sola transazione per command con tutti i suoi
 * domain event, un solo commit alla fine, rollback se fallisce un handler qualsiasi.
 * Eventi e sincronizzazioni sono quelli di Spring; il transaction manager non ha un database, quindi non serve Docker.
 */
@SpringJUnitConfig
class SpringCommandBusTest {

    @Configuration
    @Import({SpringCommandBus.class, SpringMessageDispatcher.class, TransactionDomainEvents.class, Probe.class})
    static class Config {

        @Bean
        PlatformTransactionManager transactionManager() {
            return new NoOpTransactionManager();
        }

        @Bean
        ExecutorService dbExecutor() {
            return Executors.newFixedThreadPool(2);
        }
    }

    @Autowired
    CommandBus bus;
    @Autowired
    Probe probe;

    @BeforeEach
    void reset() {
        probe.steps.clear();
        probe.outcomes.clear();
    }

    private <R> R await(Command<R> command) throws Exception {
        return bus.dispatch(command).toCompletableFuture().get(10, TimeUnit.SECONDS);
    }

    @Test
    void command_and_chained_events_share_one_transaction_on_another_thread() throws Exception {
        assertEquals("ok", await(new Start(3, -1)));

        assertEquals(List.of("command", "event-1", "event-2", "event-3"),
                probe.steps.stream().map(Step::name).toList());
        assertTrue(probe.steps.stream().allMatch(Step::inTransaction));
        assertEquals(1, probe.steps.stream().map(Step::thread).distinct().count());
        assertNotEquals(Thread.currentThread().getName(), probe.steps.getFirst().thread());
        // Un solo commit, gia' avvenuto quando lo stage si completa
        assertEquals(List.of(TransactionSynchronization.STATUS_COMMITTED), probe.outcomes);
    }

    @Test
    void failure_in_command_handler_rolls_back_and_surfaces_the_original_exception() {
        assertFailure(new Start(1, 0));
        assertEquals(1, probe.steps.size());
    }

    @Test
    void failure_in_a_later_event_handler_rolls_back_everything() {
        assertFailure(new Start(3, 2));
        assertEquals(3, probe.steps.size());
    }

    private void assertFailure(Start command) {
        var failure = assertThrows(ExecutionException.class, () -> await(command));
        assertSame(Boom.class, failure.getCause().getClass());
        assertEquals(List.of(TransactionSynchronization.STATUS_ROLLED_BACK), probe.outcomes);
    }

    @Test
    void each_command_has_its_own_transaction_and_event_queue() throws Exception {
        // Il primo fallisce con un evento ancora in coda: il secondo non deve riceverlo, su nessun thread del pool
        for (int i = 0; i < 4; i++) {
            assertThrows(ExecutionException.class, () -> await(new Start(1, 0, true)));
        }
        reset();
        for (int i = 0; i < 4; i++) {
            await(new Start(0, -1));
        }

        assertEquals(List.of("command", "command", "command", "command"),
                probe.steps.stream().map(Step::name).toList());
        assertEquals(4, probe.outcomes.size());
    }

    @Test
    void command_without_handler_fails() {
        var failure = assertThrows(ExecutionException.class, () -> await(new Unhandled()));
        assertInstanceOf(IllegalStateException.class, failure.getCause());
    }

    // ------------------------------------------------------------ messaggi e handler di prova

    static class Boom extends RuntimeException {
    }

    record Step(String name, boolean inTransaction, String thread) {
    }

    /** @see Probe#on(Start) */
    static class Start extends Command<String> {
        final int events;
        final int failAt;
        final boolean collectBeforeFailing;

        Start(int events, int failAt) {
            this(events, failAt, false);
        }

        Start(int events, int failAt, boolean collectBeforeFailing) {
            this.events = events;
            this.failAt = failAt;
            this.collectBeforeFailing = collectBeforeFailing;
        }
    }

    static class Unhandled extends Command<Void> {
    }

    record Chained(int index, Start origin, Instant occurredAt) implements DomainEvent {
    }

    static class Source extends AggregateRoot {
        Source(DomainEvent event) {
            registerEvent(event);
        }
    }

    static class Probe {
        final List<Step> steps = new CopyOnWriteArrayList<>();
        final List<Integer> outcomes = new CopyOnWriteArrayList<>();
        private final DomainEventCollector collector;

        Probe(DomainEventCollector collector) {
            this.collector = collector;
        }

        @EventListener
        public void on(Start command) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    outcomes.add(status);
                }
            });
            step("command", 0, command);
            command.reply("ok");
        }

        @EventListener
        public void on(Chained event) {
            step("event-" + event.index(), event.index(), event.origin());
        }

        private void step(String name, int index, Start origin) {
            steps.add(new Step(name, TransactionSynchronizationManager.isActualTransactionActive(),
                    Thread.currentThread().getName()));
            if (origin.collectBeforeFailing) collect(index, origin);
            if (index == origin.failAt) throw new Boom();
            if (index < origin.events) collect(index, origin);
        }

        private void collect(int index, Start origin) {
            collector.collectFrom(new Source(new Chained(index + 1, origin, Instant.now())));
        }
    }
}
