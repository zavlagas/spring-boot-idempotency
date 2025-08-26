package com.agileactors.idem.spec;

import java.time.Duration;
import java.util.Optional;

/**
 * Core interface for idempotency storage backends.
 * 
 * <p>This interface defines the contract for storing and retrieving idempotency records.
 * Implementations must be thread-safe and handle concurrent access appropriately.</p>
 * 
 * <p>The backend is responsible for managing the lifecycle of idempotency records:
 * <ul>
 *   <li>Acquiring locks for new requests</li>
 *   <li>Storing completed responses</li>
 *   <li>Retrieving existing records</li>
 *   <li>Managing TTL and cleanup</li>
 * </ul></p>
 */
public interface IdempotencyBackend {

    /**
     * Attempts to acquire an idempotency lock for the given scope and key.
     * 
     * <p>This method should be called atomically to prevent race conditions.
     * If a record already exists, it should be returned in the result.</p>
     * 
     * @param scope the scope identifier (e.g., HTTP method + pattern)
     * @param key the unique idempotency key
     * @param ttl the time-to-live for the lock
     * @param requestHash the hash of the request payload, or null if not available
     * @return the result of the acquisition attempt
     * @throws IllegalArgumentException if scope or key is null or empty
     * @throws RuntimeException if the backend encounters an error
     */
    AcquireResult tryAcquire(String scope, String key, Duration ttl, String requestHash);

    /**
     * Marks an idempotency record as completed with the provided response snapshot.
     * 
     * <p>This method should atomically update the record state to COMPLETED
     * and store the response data. The record should remain accessible
     * for subsequent duplicate requests.</p>
     * 
     * @param scope the scope identifier
     * @param key the unique idempotency key
     * @param snapshot the response snapshot to store
     * @throws IllegalArgumentException if scope, key, or snapshot is null
     * @throws IllegalStateException if the record is not in IN_PROGRESS state
     * @throws RuntimeException if the backend encounters an error
     */
    void complete(String scope, String key, StoredSnapshot snapshot);

    /**
     * Retrieves an existing idempotency record.
     * 
     * @param scope the scope identifier
     * @param key the unique idempotency key
     * @return an Optional containing the record if found, empty otherwise
     * @throws IllegalArgumentException if scope or key is null or empty
     * @throws RuntimeException if the backend encounters an error
     */
    Optional<StoredRecord> find(String scope, String key);

    /**
     * Removes an idempotency record from storage.
     * 
     * <p>This method should completely remove the record, making it
     * unavailable for future lookups.</p>
     * 
     * @param scope the scope identifier
     * @param key the unique idempotency key
     * @throws IllegalArgumentException if scope or key is null or empty
     * @throws RuntimeException if the backend encounters an error
     */
    void purge(String scope, String key);

    /**
     * Extends the TTL of an existing idempotency record.
     * 
     * <p>This method is used to keep long-running operations alive
     * and prevent premature expiration.</p>
     * 
     * @param scope the scope identifier
     * @param key the unique idempotency key
     * @param extendBy the duration to extend the TTL by
     * @throws IllegalArgumentException if scope, key, or extendBy is null
     * @throws RuntimeException if the backend encounters an error
     */
    void heartbeat(String scope, String key, Duration extendBy);
}
