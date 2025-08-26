package com.agileactors.idem.core;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Standard error response for idempotency-related errors.
 * 
 * <p>This class defines the structure of error responses returned by the
 * idempotency framework when exceptions occur. The response follows a
 * consistent format that clients can rely on for error handling.</p>
 * 
 * <p>Example response:
 * <pre>
 * {
 *   "code": "IDEMPOTENCY_KEY_MISSING",
 *   "message": "Idempotency key is required",
 *   "key": null,
 *   "scope": null,
 *   "retryAfterSeconds": null
 * }
 * </pre></p>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class IdempotencyErrorResponse {

    /**
     * Error code identifying the type of idempotency error.
     * 
     * <p>Standard error codes:
     * <ul>
     *   <li>IDEMPOTENCY_KEY_MISSING - Required header is missing</li>
     *   <li>IDEMPOTENCY_PAYLOAD_MISMATCH - Request payload differs from original</li>
     *   <li>IDEMPOTENCY_IN_PROGRESS - Request is already being processed</li>
     * </ul></p>
     */
    private final String code;

    /**
     * Human-readable error message describing the issue.
     */
    private final String message;

    /**
     * The idempotency key that caused the error, if applicable.
     * 
     * <p>This field is included when the error is related to a specific
     * idempotency key (e.g., payload mismatch, in-progress status).</p>
     */
    private final String key;

    /**
     * The scope of the idempotency record, if applicable.
     * 
     * <p>This field is included when the error is related to a specific
     * idempotency scope (e.g., endpoint and HTTP method).</p>
     */
    private final String scope;

    /**
     * Suggested retry delay in seconds, if applicable.
     * 
     * <p>This field is included when the error suggests a retry delay
     * (e.g., for in-progress requests).</p>
     */
    private final Integer retryAfterSeconds;

    /**
     * Constructs a new error response with the specified code and message.
     * 
     * @param code the error code
     * @param message the error message
     */
    public IdempotencyErrorResponse(String code, String message) {
        this(code, message, null, null, null);
    }

    /**
     * Constructs a new error response with all fields.
     * 
     * @param code the error code
     * @param message the error message
     * @param key the idempotency key
     * @param scope the scope
     * @param retryAfterSeconds the retry delay in seconds
     */
    public IdempotencyErrorResponse(String code, String message, String key, String scope, Integer retryAfterSeconds) {
        this.code = code;
        this.message = message;
        this.key = key;
        this.scope = scope;
        this.retryAfterSeconds = retryAfterSeconds;
    }

    // Getters

    public String getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }

    public String getKey() {
        return key;
    }

    public String getScope() {
        return scope;
    }

    public Integer getRetryAfterSeconds() {
        return retryAfterSeconds;
    }
}
