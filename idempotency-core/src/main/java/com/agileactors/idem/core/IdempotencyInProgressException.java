package com.agileactors.idem.core;

/**
 * Exception thrown when an idempotency record is already in progress.
 * 
 * <p>This exception is thrown when a request with an existing idempotency key
 * is received while the original request is still being processed. This indicates
 * a duplicate request that should be rejected with a retry-after suggestion.</p>
 * 
 * <p>The framework will automatically catch this exception and return an HTTP 425
 * response with the error code "IDEMPOTENCY_IN_PROGRESS" and optionally a
 * Retry-After header.</p>
 * 
 * <p>Example usage:
 * <pre>
 * if (existingRecord.state() == StoredRecord.State.IN_PROGRESS) {
 *     throw new IdempotencyInProgressException(
 *         "Request already in progress for key: " + idempotencyKey, 30);
 * }
 * </pre></p>
 */
public class IdempotencyInProgressException extends RuntimeException {

    private final String idempotencyKey;
    private final String scope;
    private final Integer retryAfterSeconds;

    /**
     * Constructs a new exception with the specified detail message.
     * 
     * @param message the detail message
     */
    public IdempotencyInProgressException(String message) {
        super(message);
        this.idempotencyKey = null;
        this.scope = null;
        this.retryAfterSeconds = null;
    }

    /**
     * Constructs a new exception with the specified detail message and retry suggestion.
     * 
     * @param message the detail message
     * @param retryAfterSeconds the number of seconds to wait before retrying
     */
    public IdempotencyInProgressException(String message, Integer retryAfterSeconds) {
        super(message);
        this.idempotencyKey = null;
        this.scope = null;
        this.retryAfterSeconds = retryAfterSeconds;
    }

    /**
     * Constructs a new exception with the specified detail message, idempotency details, and retry suggestion.
     * 
     * @param message the detail message
     * @param idempotencyKey the idempotency key that is in progress
     * @param scope the scope of the idempotency record
     * @param retryAfterSeconds the number of seconds to wait before retrying
     */
    public IdempotencyInProgressException(String message, String idempotencyKey, String scope, Integer retryAfterSeconds) {
        super(message);
        this.idempotencyKey = idempotencyKey;
        this.scope = scope;
        this.retryAfterSeconds = retryAfterSeconds;
    }

    /**
     * Constructs a new exception with the specified detail message and cause.
     * 
     * @param message the detail message
     * @param cause the cause
     */
    public IdempotencyInProgressException(String message, Throwable cause) {
        super(message, cause);
        this.idempotencyKey = null;
        this.scope = null;
        this.retryAfterSeconds = null;
    }

    /**
     * Returns the idempotency key that is in progress.
     * 
     * @return the idempotency key, or null if not specified
     */
    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    /**
     * Returns the scope of the idempotency record.
     * 
     * @return the scope, or null if not specified
     */
    public String getScope() {
        return scope;
    }

    /**
     * Returns the suggested retry delay in seconds.
     * 
     * @return the retry delay in seconds, or null if no suggestion
     */
    public Integer getRetryAfterSeconds() {
        return retryAfterSeconds;
    }
}
