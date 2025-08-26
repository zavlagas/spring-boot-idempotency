package com.agileactors.idem.spec;

import jakarta.servlet.http.HttpServletResponse;
import java.util.Map;

/**
 * Strategy for extracting canonical response headers for storage.
 * 
 * <p>The canonical response extractor is responsible for creating a
 * normalized representation of response headers that can be stored
 * and later replayed for duplicate requests.</p>
 * 
 * <p>Header extraction typically involves:
 * <ul>
 *   <li>Filtering sensitive headers (e.g., Set-Cookie, Authorization)</li>
 *   <li>Normalizing header names and values</li>
 *   <li>Preserving multi-value headers</li>
 *   <li>Excluding transport-specific headers</li>
 * </ul></p>
 */
public interface CanonicalResponseExtractor {

    /**
     * Extracts the canonical representation of response headers.
     * 
     * <p>The extracted headers should be:
     * <ul>
     *   <li>Filtered - sensitive headers removed</li>
     *   <li>Normalized - consistent formatting</li>
     *   <li>Complete - all relevant headers included</li>
     *   <li>Replayable - suitable for response reconstruction</li>
     * </ul></p>
     * 
     * <p>Common header filtering rules:
     * <ul>
     *   <li>Remove Set-Cookie (session-specific)</li>
     *   <li>Remove Authorization (security-sensitive)</li>
     *   <li>Remove Cache-Control (transport-specific)</li>
     *   <li>Keep Content-Type, Content-Length, etc.</li>
     * </ul></p>
     * 
     * @param response the HTTP response
     * @return a map of header names to lists of header values
     * @throws IllegalArgumentException if the response is null
     */
    Map<String, java.util.List<String>> snapshotHeaders(HttpServletResponse response);
}
