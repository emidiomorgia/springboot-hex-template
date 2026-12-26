package com.example.catalog.config;

import org.springframework.boot.task.ThreadPoolTaskExecutorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.CustomizableThreadFactory;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Executor dell'applicazione. Chi li usa riceve solo un {@link java.util.concurrent.Executor}:
 * la scelta dei pool resta qui, nella configurazione.
 */
@Configuration(proxyBeanMethods = false)
public class ExecutorConfig {

    /**
     * Controller bloccanti: un thread per richiesta, come il pool di un servlet container. Senza, girerebbero
     * sull'event loop e una query lenta fermerebbe tutte le altre richieste.
     */
    @Bean
    public ThreadPoolTaskExecutor webExecutor(ThreadPoolTaskExecutorBuilder builder) {
        return builder.threadNamePrefix("web-worker-").corePoolSize(200).build();
    }

    /**
     * Operazioni I/O bound sul database: query di Category insights e messaggi dei bus.
     * Dimensioni e arresto si configurano con {@code spring.task.execution.*}.
     */
    @Bean
    public ThreadPoolTaskExecutor dbExecutor(ThreadPoolTaskExecutorBuilder builder) {
        return builder.threadNamePrefix("db-worker-").build();
    }

    /**
     * Operazioni CPU bound: pool fisso di platform thread, uno per core. Piu' thread dei core non
     * renderebbero il calcolo piu' veloce; i virtual thread non aiutano perche' il calcolo non si
     * sospende mai su I/O e occuperebbe i carrier thread.
     */
    @Bean(destroyMethod = "shutdownNow")
    public ExecutorService cpuExecutor() {
        var threads = new CustomizableThreadFactory("cpu-worker-");
        threads.setDaemon(true);
        return Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors(), threads);
    }
}
