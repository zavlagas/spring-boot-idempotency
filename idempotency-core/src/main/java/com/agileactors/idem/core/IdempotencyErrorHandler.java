package com.agileactors.idem.core;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Global exception handler for idempotency-related exceptions.
 * 
 * <p>This class provides centralized error handling for all idempotency exceptions
 * thrown by the framework. It maps exceptions to appropriate HTTP status codes
 * and returns standardized error responses.</p>
 * 
 * <p>The handler automatically:
 * <ul>
 *   <li>Catches idempotency exceptions from any controller</li>
 *   <li>Maps them to appropriate HTTP status codes</li>
 *   <li>Returns consistent error response format</li>
 *   <li>Sets appropriate response headers (e.g., Retry-After)</li>
 * </ul></p>
 * 
 * <p>Error mapping:
 * <ul>
 *   <li>IdempotencyKeyMissingException → HTTP 400</li>
 *   <li>IdempotencyPayloadMismatchException → HTTP 400</li>
 *   <li>IdempotencyInProgressException → HTTP 425 (configurable)</li>
 * </ul></p>
 */
@RestControllerAdvice
public class IdempotencyErrorHandler {

    /**
     * Handles missing idempotency key exceptions.
     * 
     * <p>Returns HTTP 400 Bad Request with error code "IDEMPOTENCY_KEY_MISSING".</p>
     * 
     * @param ex the exception that was thrown
     * @return HTTP 400 response with error details
     */
    @ExceptionHandler(IdempotencyKeyMissingException.class)
    public ResponseEntity<IdempotencyErrorResponse> handleIdempotencyKeyMissing(IdempotencyKeyMissingException ex) {
        IdempotencyErrorResponse error = new IdempotencyErrorResponse(
            "IDEMPOTENCY_KEY_MISSING",
            ex.getMessage()
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(error);
    }

    /**
     * Handles payload mismatch exceptions.
     * 
     * <p>Returns HTTP 400 Bad Request with error code "IDEMPOTENCY_PAYLOAD_MISMATCH"
     * and includes the idempotency key and scope if available.</p>
     * 
     * @param ex the exception that was thrown
     * @return HTTP 400 response with error details
     */
    @ExceptionHandler(IdempotencyPayloadMismatchException.class)
    public ResponseEntity<IdempotencyErrorResponse> handleIdempotencyPayloadMismatch(IdempotencyPayloadMismatchException ex) {
        IdempotencyErrorResponse error = new IdempotencyErrorResponse(
            "IDEMPOTENCY_PAYLOAD_MISMATCH",
            ex.getMessage(),
            ex.getIdempotencyKey(),
            ex.getScope(),
            null
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(error);
    }

    /**
     * Handles in-progress idempotency exceptions.
     * 
     * <p>Returns HTTP 425 Too Early with error code "IDEMPOTENCY_IN_PROGRESS"
     * and optionally includes retry-after information. The actual HTTP status
     * code is configurable via properties.</p>
     * 
     * @param ex the exception that was thrown
     * @return HTTP 425 response with error details and optional Retry-After header
     */
    @ExceptionHandler(IdempotencyInProgressException.class)
    public ResponseEntity<IdempotencyErrorResponse> handleIdempotencyInProgress(IdempotencyInProgressException ex) {
        IdempotencyErrorResponse error = new IdempotencyErrorResponse(
            "IDEMPOTENCY_IN_PROGRESS",
            ex.getMessage(),
            ex.getIdempotencyKey(),
            ex.getScope(),
            ex.getRetryAfterSeconds()
        );
        
        ResponseEntity.BodyBuilder responseBuilder = ResponseEntity.status(HttpStatus.TOO_EARLY);
        
        // Add Retry-After header if specified
        if (ex.getRetryAfterSeconds() != null) {
            responseBuilder.header("Retry-After", String.valueOf(ex.getRetryAfterSeconds()));
        }
        
        return responseBuilder.body(error);
    }
}
