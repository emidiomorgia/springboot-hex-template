package com.example.catalog.config;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.AsyncTaskExecutor;
import org.springframework.http.HttpHeaders;
import org.springframework.web.reactive.config.BlockingExecutionConfigurer;
import org.springframework.web.reactive.config.CorsRegistry;
import org.springframework.web.reactive.config.WebFluxConfigurer;

/**
 * CORS delle API (gli endpoint di Actuator hanno una configurazione propria in application.yml) e thread dei controller.
 * <p>
 * Un controller che restituisce {@code Mono}, {@code Flux} o {@code CompletionStage} gira sull'event loop e non deve
 * mai bloccare. Tutti gli altri possono bloccare (JDBC, JPA) e WebFlux li esegue sul {@code webExecutor}.
 */
@Configuration(proxyBeanMethods = false)
public class WebConfig implements WebFluxConfigurer {

    private final String[] allowedOrigins;
    private final AsyncTaskExecutor webExecutor;

    public WebConfig(@Value("${catalog.cors.allowed-origins}") String[] allowedOrigins,
                     @Qualifier("webExecutor") AsyncTaskExecutor webExecutor) {
        this.allowedOrigins = allowedOrigins;
        this.webExecutor = webExecutor;
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                .allowedOrigins(allowedOrigins)
                .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE")
                .exposedHeaders(HttpHeaders.LOCATION);
    }

    @Override
    public void configureBlockingExecution(BlockingExecutionConfigurer configurer) {
        configurer.setExecutor(webExecutor);
    }
}
