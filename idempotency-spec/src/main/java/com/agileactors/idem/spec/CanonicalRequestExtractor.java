package com.agileactors.idem.spec;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Strategy for extracting canonical request body content.
 * 
 * <p>The canonical extractor is responsible for creating a normalized
 * representation of the request body that can be used for consistent
 * hashing and comparison.</p>
 * 
 * <p>Canonicalization typically involves:
 * <ul>
 *   <li>Sorting JSON object keys</li>
 *   <li>Normalizing whitespace and formatting</li>
 *   <li>Using consistent character encoding (UTF-8)</li>
 *   <li>Using consistent line endings (LF)</li>
 * </ul></p>
 */
public interface CanonicalRequestExtractor {

    /**
     * Extracts the canonical representation of the request body.
     * 
     * <p>The canonical body should be:
     * <ul>
     *   <li>Deterministic - same input always produces same output</li>
     *   <li>Normalized - equivalent content produces identical output</li>
     *   <li>Consistent - same across different request instances</li>
     * </ul></p>
     * 
     * <p>For JSON content, canonicalization typically involves:
     * <ul>
     *   <li>Sorting object keys alphabetically</li>
     *   <li>Removing unnecessary whitespace</li>
     *   <li>Using consistent number formatting</li>
     *   <li>Normalizing string representations</li>
     * </ul></p>
     * 
     * @param request the HTTP request
     * @param rawBody the raw request body bytes
     * @return the canonical representation of the request body
     * @throws IllegalArgumentException if the request is null
     */
    byte[] canonicalBody(HttpServletRequest request, byte[] rawBody);
}
