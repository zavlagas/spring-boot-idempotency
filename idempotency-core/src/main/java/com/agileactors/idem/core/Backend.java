package com.agileactors.idem.core;

/**
 * Enumeration of available idempotency storage backends.
 * 
 * <p>This enum defines the supported storage backends for idempotency records.
 * Each backend provides different characteristics in terms of performance,
 * persistence, and scalability.</p>
 */
public enum Backend {

    /**
     * Automatic backend selection.
     * 
     * <p>The framework will automatically select the most appropriate backend
     * based on available dependencies and configuration. This is the default
     * behavior and provides the best developer experience.</p>
     * 
     * <p>Selection priority:
     * <ol>
     *   <li>PostgreSQL if spring-boot-starter-data-jpa is available</li>
     *   <li>Redis if spring-boot-starter-data-redis is available</li>
     *   <li>In-memory fallback if no persistent backends are available</li>
     * </ol></p>
     */
    AUTO,

    /**
     * PostgreSQL backend for persistent storage.
     * 
     * <p>Uses JPA entities and database transactions to provide ACID-compliant
     * storage of idempotency records. Suitable for production environments
     * requiring data durability and consistency.</p>
     * 
     * <p>Requires:
     * <ul>
     *   <li>spring-boot-starter-data-jpa dependency</li>
     *   <li>PostgreSQL database connection</li>
     *   <li>Proper database schema setup</li>
     * </ul></p>
     */
    POSTGRES,

    /**
     * Redis backend for high-performance storage.
     * 
     * <p>Uses Redis key-value store to provide fast, in-memory storage with
     * optional persistence. Suitable for high-throughput applications and
     * environments where Redis is already available.</p>
     * 
     * <p>Requires:
     * <ul>
     *   <li>spring-boot-starter-data-redis dependency</li>
     *   <li>Redis server connection</li>
     *   <li>Proper Redis configuration</li>
     * </ul></p>
     */
    REDIS
}
