package com.agileactors.idem.core;

/**
 * Exception thrown when there's a payload mismatch between duplicate requests.
 * 
 * <p>This exception is thrown when a request with an existing idempotency key
 * has a different payload than the original request. This typically indicates
 * a client error where the same key is being used for different operations.</p>
 * 
 * <p>The framework will automatically catch this exception and return an HTTP 400
 * response with the error code "IDEMPOTENCY_PAYLOAD_MISMATCH".</p>
 * 
 * <p>Example usage:
 * <pre>
 * if (!existingRecord.requestHash().equals(currentRequestHash)) {
 *     throw new IdempotencyPayloadMismatchException(
 *         "Payload mismatch for existing idempotency key: " + idempotencyKey);
 * }
 * </pre></p>
 */
public class IdempotencyPayloadMismatchException extends RuntimeException {

    private final String idempotencyKey;
    private final String scope;

    /**
     * Constructs a new exception with the specified detail message.
     * 
     * @param message the detail message
     */
    public IdempotencyPayloadMismatchException(String message) {
        super(message);
        this.idempotencyKey = null;
        this.scope = null;
    }

    /**
     * Constructs a new exception with the specified detail message and idempotency details.
     * 
     * @param message the detail message
     * @param idempotencyKey the idempotency key that caused the mismatch
     * @param scope the scope of the idempotency record
     */
    public IdempotencyPayloadMismatchException(String message, String idempotencyKey, String scope) {
        super(message);
        this.idempotencyKey = idempotencyKey;
        this.scope = scope;
    }

    /**
     * Constructs a new exception with the specified detail message and cause.
     * 
     * @param message the detail message
     * @param cause the cause
     */
    public IdempotencyPayloadMismatchException(String message, Throwable cause) {
        super(message, cause);
        this.idempotencyKey = null;
        this.scope = null;
    }

    /**
     * Returns the idempotency key that caused the mismatch.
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
}
