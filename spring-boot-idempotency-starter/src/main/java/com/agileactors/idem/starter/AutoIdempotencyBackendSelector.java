package com.agileactors.idem.starter;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Automatically selects the appropriate idempotency backend based on available dependencies.
 * 
 * <p>This selector is enabled when {@code idempotency.backend=auto} (which is the default).
 * It will:</p>
 * <ul>
 *   <li>Select Redis if {@link org.springframework.data.redis.connection.RedisConnectionFactory} is present</li>
 *   <li>Select PostgreSQL if {@link javax.sql.DataSource} is present (and Redis is not)</li>
 *   <li>Throw an {@link IllegalStateException} if neither is available</li>
 * </ul>
 * 
 * <p>The selection is logged at INFO level for debugging purposes.</p>
 */
public class AutoIdempotencyBackendSelector {

    private static final Logger logger = LoggerFactory.getLogger(AutoIdempotencyBackendSelector.class);

    /**
     * Determines which backend should be used based on available dependencies.
     * 
     * @return the selected backend type
     * @throws IllegalStateException if no suitable backend is available
     */
    public BackendType selectBackend() {
        if (isRedisAvailable()) {
            logger.info("Auto-selecting Redis backend for idempotency (RedisConnectionFactory found)");
            return BackendType.REDIS;
        } else if (isPostgresAvailable()) {
            logger.info("Auto-selecting PostgreSQL backend for idempotency (DataSource found)");
            return BackendType.POSTGRES;
        } else {
            String message = "No suitable idempotency backend found. " +
                "Please ensure either RedisConnectionFactory or DataSource is available, " +
                "or explicitly configure idempotency.backend=redis or idempotency.backend=postgres";
            logger.error(message);
            throw new IllegalStateException(message);
        }
    }

    /**
     * Checks if Redis is available by looking for RedisConnectionFactory.
     * 
     * @return true if Redis is available, false otherwise
     */
    private boolean isRedisAvailable() {
        try {
            Class.forName("org.springframework.data.redis.connection.RedisConnectionFactory");
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    /**
     * Checks if PostgreSQL is available by looking for DataSource.
     * 
     * @return true if PostgreSQL is available, false otherwise
     */
    private boolean isPostgresAvailable() {
        try {
            Class.forName("javax.sql.DataSource");
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    /**
     * Represents the available backend types.
     */
    public enum BackendType {
        REDIS,
        POSTGRES
    }
}
