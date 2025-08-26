package com.agileactors.idem.backend.redis;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.NestedConfigurationProperty;

/**
 * Configuration properties for Redis idempotency backend.
 */
@ConfigurationProperties(prefix = "idempotency.redis")
public class RedisIdempotencyProperties {

    /**
     * Key prefix for idempotency records.
     */
    private String keyPrefix = "idem";

    /**
     * TTL for completed records in seconds (retention period).
     */
    private int retentionSeconds = 86400; // 24 hours

    /**
     * Dedicated Redis connection properties.
     */
    @NestedConfigurationProperty
    private RedisConnectionProperties connection = new RedisConnectionProperties();

    public String getKeyPrefix() {
        return keyPrefix;
    }

    public void setKeyPrefix(String keyPrefix) {
        this.keyPrefix = keyPrefix;
    }

    public int getRetentionSeconds() {
        return retentionSeconds;
    }

    public void setRetentionSeconds(int retentionSeconds) {
        this.retentionSeconds = retentionSeconds;
    }

    public RedisConnectionProperties getConnection() {
        return connection;
    }

    public void setConnection(RedisConnectionProperties connection) {
        this.connection = connection;
    }

    /**
     * Redis connection properties for dedicated connection.
     */
    public static class RedisConnectionProperties {
        private String host = "localhost";
        private int port = 6379;
        private String password;
        private int database = 0;
        private int timeout = 2000;
        private int maxConnections = 8;
        private int minIdleConnections = 2;

        public String getHost() {
            return host;
        }

        public void setHost(String host) {
            this.host = host;
        }

        public int getPort() {
            return port;
        }

        public void setPort(int port) {
            this.port = port;
        }

        public String getPassword() {
            return password;
        }

        public void setPassword(String password) {
            this.password = password;
        }

        public int getDatabase() {
            return database;
        }

        public void setDatabase(int database) {
            this.database = database;
        }

        public int getTimeout() {
            return timeout;
        }

        public void setTimeout(int timeout) {
            this.timeout = timeout;
        }

        public int getMaxConnections() {
            return maxConnections;
        }

        public void setMaxConnections(int maxConnections) {
            this.maxConnections = maxConnections;
        }

        public int getMinIdleConnections() {
            return minIdleConnections;
        }

        public void setMinIdleConnections(int minIdleConnections) {
            this.minIdleConnections = minIdleConnections;
        }
    }
}
