package com.agileactors.idem.spec;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Strategy for resolving the idempotency key from an HTTP request.
 * 
 * <p>The idempotency key is a unique identifier that allows the framework
 * to detect and handle duplicate requests appropriately.</p>
 * 
 * <p>Keys are typically extracted from HTTP headers (e.g., "Idempotency-Key")
 * but can also be derived from request parameters, body content, or other
 * request attributes depending on the implementation.</p>
 */
public interface KeyResolver {

    /**
     * Resolves the idempotency key from an HTTP request.
     * 
     * <p>The resolved key should be:
     * <ul>
     *   <li>Unique for each distinct request</li>
     *   <li>Consistent for duplicate requests</li>
     *   <li>Stable across different request instances</li>
     * </ul></p>
     * 
     * <p>Common key sources include:
     * <ul>
     *   <li>Idempotency-Key header</li>
     *   <li>X-Idempotency-Key header</li>
     *   <li>Request body hash</li>
     *   <li>Combination of user ID and timestamp</li>
     * </ul></p>
     * 
     * @param request the HTTP request
     * @param headerName the name of the header containing the idempotency key
     * @return the resolved idempotency key, or null if no key could be resolved
     * @throws IllegalArgumentException if the request is null
     */
    String resolveKey(HttpServletRequest request, String headerName);
}
