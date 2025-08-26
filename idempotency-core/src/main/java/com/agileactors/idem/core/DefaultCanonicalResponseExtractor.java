package com.agileactors.idem.core;

import com.agileactors.idem.spec.CanonicalResponseExtractor;
import jakarta.servlet.http.HttpServletResponse;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Default implementation of {@link CanonicalResponseExtractor} that filters
 * out hop-by-hop headers and provides safe header storage.
 * 
 * <p>This implementation removes headers that are not suitable for storage:
 * <ul>
 *   <li>Connection - hop-by-hop header</li>
 *   <li>Transfer-Encoding - hop-by-hop header</li>
 *   <li>Keep-Alive - connection-specific</li>
 *   <li>Proxy-* - proxy-specific headers</li>
 *   <li>Trailer - chunked transfer specific</li>
 * </ul></p>
 * 
 * <p>Headers are normalized to lowercase keys for consistent storage and retrieval.</p>
 */
public class DefaultCanonicalResponseExtractor implements CanonicalResponseExtractor {

    private static final List<String> HOP_BY_HOP_HEADERS = List.of(
        "connection",
        "keep-alive",
        "proxy-authenticate",
        "proxy-authorization",
        "te",
        "trailers",
        "transfer-encoding",
        "upgrade"
    );

    /**
     * Determines whether a header should be included in the snapshot.
     * 
     * @param headerName the header name to check
     * @return true if the header should be included
     */
    private boolean shouldIncludeHeader(String headerName) {
        if (headerName == null || headerName.trim().isEmpty()) {
            return false;
        }

        String lowerHeaderName = headerName.toLowerCase();
        
        // Exclude hop-by-hop headers
        if (HOP_BY_HOP_HEADERS.contains(lowerHeaderName)) {
            return false;
        }

        // Exclude headers that start with common proxy prefixes
        if (lowerHeaderName.startsWith("proxy-") || 
            lowerHeaderName.startsWith("x-forwarded-") ||
            lowerHeaderName.startsWith("x-real-")) {
            return false;
        }

        return true;
    }

    @Override
    public Map<String, List<String>> snapshotHeaders(HttpServletResponse response) {
        if (response == null) {
            throw new IllegalArgumentException("Response cannot be null");
        }

        Map<String, List<String>> filteredHeaders = new HashMap<>();
        
        // Get all header names from the response
        for (String headerName : response.getHeaderNames()) {
            if (shouldIncludeHeader(headerName)) {
                List<String> headerValues = new ArrayList<>();
                
                // Get all values for this header
                for (String headerValue : response.getHeaders(headerName)) {
                    if (headerValue != null && !headerValue.trim().isEmpty()) {
                        headerValues.add(headerValue);
                    }
                }
                
                if (!headerValues.isEmpty()) {
                    // Store with lowercase key for consistency
                    filteredHeaders.put(headerName.toLowerCase(), headerValues);
                }
            }
        }

        return filteredHeaders;
    }

    /**
     * Gets the list of hop-by-hop headers that are excluded from storage.
     * 
     * @return an unmodifiable list of excluded header names
     */
    public static List<String> getHopByHopHeaders() {
        return HOP_BY_HOP_HEADERS;
    }
}
