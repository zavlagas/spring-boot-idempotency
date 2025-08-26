package com.agileactors.idem.core;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Annotation to mark methods that should be protected by idempotency.
 * 
 * <p>When applied to a method, the framework will automatically:
 * <ul>
 *   <li>Extract the idempotency key from the specified header</li>
 *   <li>Check for existing idempotency records</li>
 *   <li>Store the response for duplicate requests</li>
 *   <li>Handle concurrent requests appropriately</li>
 * </ul></p>
 * 
 * <p>This annotation can be applied to any public method in a Spring-managed bean.
 * The method should be part of a REST endpoint or service method that can benefit
 * from idempotency protection.</p>
 * 
 * <p>Example usage:
 * <pre>
 * &#64;Idempotent(header = "X-Custom-Key", ttlSeconds = 3600)
 * public ResponseEntity&lt;User&gt; createUser(@RequestBody CreateUserRequest request) {
 *     // Method implementation
 * }
 * </pre></p>
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Idempotent {

    /**
     * The HTTP header name containing the idempotency key.
     * 
     * <p>Default is "Idempotency-Key". The header value should contain
     * a unique identifier for the request that can be used to detect
     * duplicates.</p>
     * 
     * @return the header name for the idempotency key
     */
    String header() default "Idempotency-Key";

    /**
     * Time-to-live for the idempotency record in seconds.
     * 
     * <p>After this duration, the record will be automatically cleaned up.
     * Default is 86400 seconds (24 hours).</p>
     * 
     * <p>For long-running operations, consider using a longer TTL or
     * implementing heartbeat functionality to extend the TTL.</p>
     * 
     * @return the TTL in seconds
     */
    int ttlSeconds() default 86400;

    /**
     * Whether to include the request hash in the idempotency record.
     * 
     * <p>When true, the framework will compute a hash of the request payload
     * and store it. This allows detection of payload mismatches between
     * duplicate requests with the same key.</p>
     * 
     * <p>Default is true. Set to false only if payload consistency is not
     * a concern for the annotated method.</p>
     * 
     * @return true if request hash should be included, false otherwise
     */
    boolean includeRequestHash() default true;
}
