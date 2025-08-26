package com.agileactors.idem.spec;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Strategy for hashing HTTP requests to detect payload mismatches.
 * 
 * <p>The request hasher is responsible for creating a consistent hash
 * of the request payload that can be used to detect when duplicate
 * requests have different content.</p>
 * 
 * <p>Hashing should be deterministic and produce the same result
 * for identical request content, while being sensitive enough to
 * detect meaningful differences.</p>
 */
public interface RequestHasher {

    /**
     * Creates a hash of the HTTP request.
     * 
     * <p>The hash should be:
     * <ul>
     *   <li>Deterministic - same input always produces same output</li>
     *   <li>Consistent - identical requests produce identical hashes</li>
     *   <li>Collision-resistant - different requests produce different hashes</li>
     *   <li>Efficient - fast to compute for performance</li>
     * </ul></p>
     * 
     * <p>The hash is typically computed from:
     * <ul>
     *   <li>Request body content</li>
     *   <li>Query parameters</li>
     *   <li>Path parameters</li>
     *   <li>Relevant headers (excluding authentication headers)</li>
     * </ul></p>
     * 
     * @param request the HTTP request to hash
     * @param canonicalBody the canonical representation of the request body
     * @return a hexadecimal string representation of the hash
     * @throws IllegalArgumentException if the request is null
     */
    String hash(HttpServletRequest request, byte[] canonicalBody);
}
