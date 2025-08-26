package com.agileactors.idem.backend.postgres;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for PostgreSQL idempotency backend.
 */
@ConfigurationProperties(prefix = "idempotency.postgres")
public class PostgresIdempotencyProperties {

    /**
     * Database schema name for idempotency tables.
     * Default: "public"
     */
    private String schema = "public";

    /**
     * Table name for idempotency records.
     * Default: "idempotency_records"
     */
    private String table = "idempotency_records";

    /**
     * JDBC URL for dedicated DataSource (optional).
     * If not set, uses the host application's DataSource.
     */
    private String url;

    /**
     * Database username for dedicated DataSource.
     */
    private String username;

    /**
     * Database password for dedicated DataSource.
     */
    private String password;

    /**
     * Maximum connection pool size for dedicated DataSource.
     * Default: 10
     */
    private int maxPoolSize = 10;

    /**
     * Minimum idle connections for dedicated DataSource.
     * Default: 2
     */
    private int minIdle = 2;

    /**
     * Connection timeout in milliseconds for dedicated DataSource.
     * Default: 30000 (30 seconds)
     */
    private long connectionTimeout = 30000;

    /**
     * Idle timeout in milliseconds for dedicated DataSource.
     * Default: 600000 (10 minutes)
     */
    private long idleTimeout = 600000;

    /**
     * Maximum lifetime in milliseconds for dedicated DataSource.
     * Default: 1800000 (30 minutes)
     */
    private long maxLifetime = 1800000;

    // Getters and setters

    public String getSchema() {
        return schema;
    }

    public void setSchema(String schema) {
        this.schema = schema;
    }

    public String getTable() {
        return table;
    }

    public void setTable(String table) {
        this.table = table;
    }

    public String getUrl() {
        return url;
    }

    public void setUrl(String url) {
        this.url = url;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public int getMaxPoolSize() {
        return maxPoolSize;
    }

    public void setMaxPoolSize(int maxPoolSize) {
        this.maxPoolSize = maxPoolSize;
    }

    public int getMinIdle() {
        return minIdle;
    }

    public void setMinIdle(int minIdle) {
        this.minIdle = minIdle;
    }

    public long getConnectionTimeout() {
        return connectionTimeout;
    }

    public void setConnectionTimeout(long connectionTimeout) {
        this.connectionTimeout = connectionTimeout;
    }

    public long getIdleTimeout() {
        return idleTimeout;
    }

    public void setIdleTimeout(long idleTimeout) {
        this.idleTimeout = idleTimeout;
    }

    public long getMaxLifetime() {
        return maxLifetime;
    }

    public void setMaxLifetime(long maxLifetime) {
        this.maxLifetime = maxLifetime;
    }
}
