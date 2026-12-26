package com.example.catalog.config;

import com.zaxxer.hikari.HikariDataSource;
import jakarta.persistence.EntityManagerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.jdbc.autoconfigure.DataSourceProperties;
import org.springframework.boot.jdbc.autoconfigure.JdbcConnectionDetails;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.orm.jpa.JpaTransactionManager;

/**
 * JDBC e R2DBC nella stessa applicazione. Spring Boot considera i due stack alternativi: se trova una
 * {@code ConnectionFactory} R2DBC non crea il {@code DataSource} ne', in presenza di un altro transaction manager,
 * quello di JPA. Qui si dichiarano entrambi; la parte R2DBC resta quella automatica.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(DataSourceProperties.class)
public class PersistenceConfig {

    /** Usato da Hibernate e Flyway. {@link JdbcConnectionDetails} c'e' solo con i container di test. */
    @Bean
    @ConfigurationProperties("spring.datasource.hikari")
    public HikariDataSource dataSource(DataSourceProperties properties,
                                       ObjectProvider<JdbcConnectionDetails> connectionDetails) {
        var builder = properties.initializeDataSourceBuilder().type(HikariDataSource.class);
        connectionDetails.ifAvailable(details -> builder
                .url(details.getJdbcUrl())
                .username(details.getUsername())
                .password(details.getPassword()));
        return builder.build();
    }

    /** {@code @Primary}: e' quello di {@code @Transactional}. Lo stack reattivo usa {@code ReactiveTransactions}. */
    @Bean
    @Primary
    public JpaTransactionManager transactionManager(EntityManagerFactory entityManagerFactory) {
        return new JpaTransactionManager(entityManagerFactory);
    }
}
