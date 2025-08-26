package com.agileactors.idem.spec;

import java.time.Instant;
import java.util.Optional;

/**
 * Represents a stored idempotency record.
 * 
 * <p>This interface defines the structure of an idempotency record as stored
 * in the backend. Records can be in different states and contain various
 * metadata about the request and response.</p>
 */
public interface StoredRecord {

    /**
     * The state of an idempotency record.
     */
    enum State {
        /**
         * The request is currently being processed.
         * Subsequent requests with the same key should be rejected.
         */
        IN_PROGRESS,

        /**
         * The request has been completed successfully.
         * Subsequent requests with the same key should return the stored response.
         */
        COMPLETED
    }

    /**
     * Returns the scope identifier for this record.
     * 
     * <p>The scope typically represents the HTTP method and URL pattern
     * that this record applies to.</p>
     * 
     * @return the scope identifier
     */
    String scope();

    /**
     * Returns the unique idempotency key for this record.
     * 
     * @return the idempotency key
     */
    String key();

    /**
     * Returns the current state of this record.
     * 
     * @return the record state
     */
    State state();

    /**
     * Returns the hash of the request payload.
     * 
     * <p>This hash is used to detect payload mismatches between
     * duplicate requests.</p>
     * 
     * @return the request hash
     */
    String requestHash();

    /**
     * Returns the HTTP status code of the response.
     * 
     * <p>This field is only meaningful when the record is in COMPLETED state.</p>
     * 
     * @return the HTTP status code, or null if not yet completed
     */
    Integer status();

    /**
     * Returns the HTTP headers of the response as a JSON string.
     * 
     * <p>This field is only meaningful when the record is in COMPLETED state.
     * Headers are serialized to JSON for storage efficiency.</p>
     * 
     * @return the headers as JSON string, or null if not yet completed
     */
    String headersJson();

    /**
     * Indicates whether the response body was truncated during storage.
     * 
     * <p>This field is only meaningful when the record is in COMPLETED state.
     * Large response bodies may be truncated to respect storage limits.</p>
     * 
     * @return true if the body was truncated, false otherwise, or null if not yet completed
     */
    Boolean bodyTruncated();

    /**
     * Returns the content type of the response.
     * 
     * <p>This field is only meaningful when the record is in COMPLETED state.</p>
     * 
     * @return the content type, or null if not yet completed
     */
    String contentType();

    /**
     * Returns the timestamp when this record was created.
     * 
     * @return the creation timestamp
     */
    Instant createdAt();

    /**
     * Returns the timestamp when this record will expire.
     * 
     * <p>Records that exceed their TTL should be automatically cleaned up
     * by the backend implementation.</p>
     * 
     * @return the expiration timestamp
     */
    Instant expiresAt();

    /**
     * Returns the version number of this record.
     * 
     * <p>Version numbers are used for optimistic locking and conflict detection
     * when updating records.</p>
     * 
     * @return the version number
     */
    long version();

    /**
     * Returns the response body bytes.
     * 
     * <p>This field is only meaningful when the record is in COMPLETED state.
     * The body may be truncated if it exceeds storage limits.</p>
     * 
     * @return an Optional containing the body bytes, or empty if not yet completed
     */
    Optional<byte[]> bodyBytes();
}
