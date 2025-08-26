package com.agileactors.idem.spec;

/**
 * Result of an attempt to acquire an idempotency lock.
 * 
 * <p>This interface provides information about whether the acquisition was successful
 * and any existing record that was found during the attempt.</p>
 */
public interface AcquireResult {

    /**
     * Indicates whether the idempotency lock was successfully acquired.
     * 
     * <p>A lock is considered acquired if:
     * <ul>
     *   <li>No existing record was found for the scope/key combination, or</li>
     *   <li>An existing record was found but is in COMPLETED state</li>
     * </ul></p>
     * 
     * @return true if the lock was acquired, false otherwise
     */
    boolean acquired();

    /**
     * Returns any existing idempotency record found during the acquisition attempt.
     * 
     * <p>This method returns a non-null value when:
     * <ul>
     *   <li>An existing record was found in IN_PROGRESS state (lock not acquired)</li>
     *   <li>An existing record was found in COMPLETED state (lock acquired)</li>
     * </ul></p>
     * 
     * <p>This method returns null when no existing record was found (lock acquired).</p>
     * 
     * @return the existing record if found, null otherwise
     */
    StoredRecord existing();
}
