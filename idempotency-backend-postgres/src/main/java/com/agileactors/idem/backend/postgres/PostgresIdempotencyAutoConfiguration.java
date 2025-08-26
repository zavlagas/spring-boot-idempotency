package com.agileactors.idem.backend.postgres;

import com.agileactors.idem.spec.IdempotencyBackend;
import org.flywaydb.core.Flyway;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;
import java.util.HashMap;
import java.util.Map;

/**
 * Auto-configuration for PostgreSQL idempotency backend.
 * Only activated when idempotency.backend=postgres and DataSource is available.
 */
@Configuration
@ConditionalOnProperty(prefix = "idempotency", name = "backend", havingValue = "postgres")
@ConditionalOnClass(javax.sql.DataSource.class)
public class PostgresIdempotencyAutoConfiguration {

    /**
     * Configuration properties for PostgreSQL backend.
     */
    @Bean
    @ConfigurationProperties(prefix = "idempotency.postgres")
    public PostgresIdempotencyProperties postgresIdempotencyProperties() {
        return new PostgresIdempotencyProperties();
    }

    /**
     * Provides the PostgreSQL idempotency backend implementation.
     * Uses the host DataSource by default, or creates a dedicated one if configured.
     */
    @Bean
    public IdempotencyBackend postgresIdempotencyBackend(
            PostgresIdempotencyProperties properties,
            DataSource dataSource) {
        
        // Use dedicated DataSource if configured, otherwise use host DataSource
        DataSource targetDataSource = properties.getUrl() != null ? 
            createDedicatedDataSource(properties) : dataSource;
        
        JdbcTemplate jdbcTemplate = new JdbcTemplate(targetDataSource);
        
        return new JdbcIdempotencyBackend(
            jdbcTemplate,
            properties.getSchema(),
            properties.getTable()
        );
    }

    /**
     * Creates a Flyway bean for idempotency database migrations.
     * This ensures the idempotency tables are created before the backend is used.
     */
    @Bean
    public Flyway idempotencyFlyway(
            PostgresIdempotencyProperties properties,
            DataSource dataSource) {
        
        Flyway flyway = Flyway.configure()
            .dataSource(dataSource)
            .locations("classpath:db/migration")
            .placeholders(createPlaceholders(properties))
            .load();
        
        flyway.migrate();
        return flyway;
    }

    /**
     * Creates a dedicated DataSource for idempotency operations if configured.
     * This allows separation of concerns and different connection pools.
     */
    private DataSource createDedicatedDataSource(PostgresIdempotencyProperties properties) {
        // For now, we'll use a simple HikariCP DataSource
        // In a production environment, you might want to use Spring Boot's DataSourceBuilder
        com.zaxxer.hikari.HikariDataSource dataSource = new com.zaxxer.hikari.HikariDataSource();
        dataSource.setJdbcUrl(properties.getUrl());
        dataSource.setUsername(properties.getUsername());
        dataSource.setPassword(properties.getPassword());
        dataSource.setDriverClassName("org.postgresql.Driver");
        
        // Set reasonable defaults
        dataSource.setMaximumPoolSize(properties.getMaxPoolSize());
        dataSource.setMinimumIdle(properties.getMinIdle());
        dataSource.setConnectionTimeout(properties.getConnectionTimeout());
        dataSource.setIdleTimeout(properties.getIdleTimeout());
        dataSource.setMaxLifetime(properties.getMaxLifetime());
        
        return dataSource;
    }

    private Map<String, String> createPlaceholders(PostgresIdempotencyProperties properties) {
        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("schema", properties.getSchema());
        placeholders.put("table", properties.getTable());
        return placeholders;
    }
}
