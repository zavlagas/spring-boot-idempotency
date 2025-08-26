package com.agileactors.idem.core;

/**
 * Exception thrown when an idempotency key is missing from the request.
 * 
 * <p>This exception is thrown when a method annotated with {@link Idempotent}
 * is called but the required idempotency key header is not present in the request.</p>
 * 
 * <p>The framework will automatically catch this exception and return an HTTP 400
 * response with the error code "IDEMPOTENCY_KEY_MISSING".</p>
 * 
 * <p>Example usage:
 * <pre>
 * if (idempotencyKey == null || idempotencyKey.trim().isEmpty()) {
 *     throw new IdempotencyKeyMissingException("Idempotency key is required");
 * }
 * </pre></p>
 */
public class IdempotencyKeyMissingException extends RuntimeException {

    /**
     * Constructs a new exception with the specified detail message.
     * 
     * @param message the detail message
     */
    public IdempotencyKeyMissingException(String message) {
        super(message);
    }

    /**
     * Constructs a new exception with the specified detail message and cause.
     * 
     * @param message the detail message
     * @param cause the cause
     */
    public IdempotencyKeyMissingException(String message, Throwable cause) {
        super(message, cause);
    }
}
